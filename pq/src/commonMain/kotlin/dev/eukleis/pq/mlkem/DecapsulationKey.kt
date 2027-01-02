package dev.eukleis.pq.mlkem

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf
import dev.eukleis.hashes.Sha3_512
import dev.eukleis.hashes.Shake256

/**
 * The private key of ML-KEM.
 *
 * @property s the transforms of the secret polynomials, one after the other, with numbers from 0 to q - 1
 * @param z the 32 secret bytes that the result for a wrong ciphertext comes from
 */
internal class DecapsulationKey(
    val encapsulationKey: EncapsulationKey,
    val s: ShortArray,
    private val z: ByteArray,
) {
    private val parameters = encapsulationKey.parameters

    /**
     * Algorithm 18, ML-KEM.Decaps_internal: the shared secret that [ciphertext] carries.
     *
     * For a ciphertext that [EncapsulationKey.encapsulate] did not make for this key, the result is
     * a hash of [z] and the ciphertext. Nothing else shows that the ciphertext was wrong.
     *
     * It throws an [IllegalArgumentException] when [ciphertext] has another size.
     */
    @OptIn(InternalEukleisApi::class)
    fun decapsulate(ciphertext: ByteArray): ByteArray {
        require(ciphertext.size == parameters.ciphertextSize) {
            "a ciphertext of ${parameters.name} has ${parameters.ciphertextSize} bytes, not ${ciphertext.size}"
        }
        // One copy for all steps, because another thread can change the array of the caller.
        val received = ciphertext.copyOf()
        val message = decrypt(received)
        val expected = encapsulationKey.encapsulate(message)
        message.fill(0)

        val sharedSecret = Shake256().update(z).update(received).digest(SEED_SIZE)
        val mask = maskOf(haveSameBytes(expected.ciphertext, received))
        for (index in sharedSecret.indices) {
            val rejection = sharedSecret[index].toInt()
            sharedSecret[index] = (rejection xor (mask and (rejection xor expected.sharedSecret[index].toInt()))).toByte()
        }
        expected.sharedSecret.fill(0)
        // For a wrong ciphertext, these bytes show what the message was.
        expected.ciphertext.fill(0)
        return sharedSecret
    }

    /** Algorithm 15, K-PKE.Decrypt. */
    private fun decrypt(ciphertext: ByteArray): ByteArray {
        val k = parameters.k
        val message = ByteArray(SEED_SIZE)
        val u = NttVector(k)
        for (index in 0 until k) {
            decode(parameters.du, ciphertext, 32 * parameters.du * index) { place, number ->
                u.numbers[N * index + place] = decompress(number, parameters.du)
            }
        }
        u.transform()
        val numbers = IntArray(N)
        innerProduct(s, 0, N, u, numbers)
        inverseNtt(numbers)
        // v minus the product of s and u is q/2 for a bit that is 1, and 0 for the others, plus noise.
        decode(parameters.dv, ciphertext, 32 * parameters.du * k) { place, number ->
            numbers[place] = decompress(number, parameters.dv) - numbers[place]
        }
        encode(1, message, 0) { compress(canonical(numbers[it]), 1) }
        numbers.fill(0)
        return message
    }
}

/** 1 when [a] and [b], which have the same size, hold the same bytes, and 0 when they do not. */
private fun haveSameBytes(a: ByteArray, b: ByteArray): Int {
    var difference = 0
    for (index in a.indices) difference = difference or (a[index].toInt() xor b[index].toInt())
    return 1 - ((difference or (0 - difference)) ushr 31)
}

/** 2^32 mod q. [montgomeryReduce] of a product with it multiplies by 2^16. */
private const val SQUARE_OF_TWO_TO_THE_16 = 1353

/** Algorithm 16, ML-KEM.KeyGen_internal. The 64 bytes of [seed] are d and then z. */
internal fun generateKey(parameters: ParameterSet, seed: ByteArray): DecapsulationKey {
    val k = parameters.k
    // The first half is the seed of the matrix, which is public, and the second half that of the noise.
    val seeds = Sha3_512().update(seed, 0, SEED_SIZE).update(byteArrayOf(k.toByte())).digest()
    val matrix = matrixOf(parameters, seeds, 0)
    val bytes = ByteArray(parameters.encapsulationKeySize)
    val product = IntArray(N)
    val error = IntArray(N)
    val s = NttVector(k)
    val noise = Noise(seeds, SEED_SIZE)
    for (index in 0 until k) noise.next(parameters.eta1, s.numbers, N * index)
    s.transform()

    // t is the product of the matrix and s, plus noise. The key holds its transform.
    for (row in 0 until k) {
        innerProduct(matrix, N * k * row, N, s, product)
        noise.next(parameters.eta1, error, 0)
        ntt(error)
        // innerProduct has divided by 2^16.
        encode(12, bytes, 384 * row) { canonical(montgomeryReduce(SQUARE_OF_TWO_TO_THE_16 * product[it]) + error[it]) }
    }
    seeds.copyInto(bytes, 384 * k, 0, SEED_SIZE)

    val canonicalS = ShortArray(N * k) { canonical(s.numbers[it]).toShort() }
    noise.clear()
    seeds.fill(0)
    s.clear()
    product.fill(0)
    error.fill(0)
    return DecapsulationKey(EncapsulationKey(parameters, bytes, matrix), canonicalS, seed.copyOfRange(SEED_SIZE, 2 * SEED_SIZE))
}
