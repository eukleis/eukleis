package dev.eukleis.pq.mlkem

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf
import dev.eukleis.hashes.Sha3_512
import dev.eukleis.hashes.sha3_256
import dev.eukleis.pq.Encapsulation

/** q/2, rounded up. A message bit of 1 stands for it. */
private const val HALF_OF_Q = (Q + 1) / 2

/**
 * The public key of ML-KEM: t = A·s + e, and the seed of the matrix A.
 *
 * It throws an [IllegalArgumentException] for bytes that do not pass the two checks of section 7.2 of
 * FIPS 203: the length, and whether each number is below q.
 *
 * @param bytes the encoding of the key, which the object copies
 * @param matrix the result of [matrixOf] for the seed in [bytes], if the caller has it
 */
internal class EncapsulationKey(val parameters: ParameterSet, bytes: ByteArray, matrix: ShortArray? = null) {
    val bytes: ByteArray = bytes.copyOf()

    /** The transforms of the polynomials of t, one after the other. */
    private val t = ShortArray(N * parameters.k)

    // The matrix and the hash take most of the time of the first encapsulation.
    private val matrix: ShortArray by lazy { matrix ?: matrixOf(parameters, this.bytes, 384 * parameters.k) }
    private val hash: ByteArray by lazy { sha3_256(this.bytes) }

    init {
        // this.bytes, because another thread can change those of the caller after the check.
        val size = this.bytes.size
        require(size == parameters.encapsulationKeySize) {
            "a public key of ${parameters.name} has ${parameters.encapsulationKeySize} bytes, not $size"
        }
        for (index in 0 until parameters.k) {
            require(decodeCanonical(this.bytes, 384 * index, t, N * index)) { "the public key holds a number of $Q or more" }
        }
    }

    /** Algorithm 17, ML-KEM.Encaps_internal: the shared secret and the ciphertext for the 32 random bytes of [message]. */
    fun encapsulate(message: ByteArray): Encapsulation {
        // The first half is the shared secret, and the second half the seed of the noise.
        val secrets = Sha3_512().update(message).update(hash).digest()
        val ciphertext = encrypt(message, secrets)
        val sharedSecret = secrets.copyOf(SEED_SIZE)
        secrets.fill(0)
        return Encapsulation(sharedSecret, ciphertext)
    }

    /** Algorithm 14, K-PKE.Encrypt. The seed of the noise is the second half of [secrets]. */
    @OptIn(InternalEukleisApi::class)
    private fun encrypt(message: ByteArray, secrets: ByteArray): ByteArray {
        val k = parameters.k
        val ciphertext = ByteArray(parameters.ciphertextSize)
        val product = IntArray(N)
        val error = IntArray(N)
        val r = NttVector(k)
        val noise = Noise(secrets, SEED_SIZE)
        for (index in 0 until k) noise.next(parameters.eta1, r.numbers, N * index)
        r.transform()

        // u is the product of the transposed matrix and r, plus noise.
        for (column in 0 until k) {
            innerProduct(matrix, N * column, N * k, r, product)
            inverseNtt(product)
            noise.next(ETA2, error, 0)
            encode(parameters.du, ciphertext, 32 * parameters.du * column) { compress(canonical(product[it] + error[it]), parameters.du) }
        }

        // v is the product of t and r, plus noise, plus q/2 for each bit of the message that is 1.
        innerProduct(t, 0, N, r, product)
        inverseNtt(product)
        noise.next(ETA2, error, 0)
        // With decompress(bit, 1), LLVM compiled a branch on each bit of the message for x64. The time of
        // decapsulate can then give the private key away, as with the C code of CVE-2024-37880.
        decode(1, message, 0) { index, bit -> error[index] += maskOf(bit) and HALF_OF_Q }
        encode(parameters.dv, ciphertext, 32 * parameters.du * k) { compress(canonical(product[it] + error[it]), parameters.dv) }

        noise.clear()
        r.clear()
        product.fill(0)
        error.fill(0)
        return ciphertext
    }
}

/**
 * The matrix A for the seed of 32 bytes that [bytes] hold from [start]: the transforms of its
 * polynomials, one row after the other.
 */
internal fun matrixOf(parameters: ParameterSet, bytes: ByteArray, start: Int): ShortArray {
    val k = parameters.k
    val matrix = ShortArray(N * k * k)
    val seed = ByteArray(SEED_SIZE + 2)
    bytes.copyInto(seed, 0, start, start + SEED_SIZE)
    for (row in 0 until k) {
        for (column in 0 until k) {
            seed[SEED_SIZE] = column.toByte()
            seed[SEED_SIZE + 1] = row.toByte()
            sampleUniformVariableTime(seed, matrix, N * (k * row + column))
        }
    }
    return matrix
}
