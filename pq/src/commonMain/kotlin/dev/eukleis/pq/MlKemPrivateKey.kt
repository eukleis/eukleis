package dev.eukleis.pq

import dev.eukleis.pq.mlkem.DecapsulationKey
import dev.eukleis.pq.mlkem.EncapsulationKey
import dev.eukleis.pq.mlkem.ParameterSet
import dev.eukleis.pq.mlkem.generateKey

/** The number of bytes in the seed of a private key: d and z of FIPS 203, in this order. */
internal const val PRIVATE_KEY_SEED_SIZE = 64

/**
 * A private key of ML-KEM: what the private keys of the three parameter sets share. FIPS 203 calls it
 * a decapsulation key.
 *
 * The object holds the seed of 64 bytes. The first use of [publicKey] or of [decapsulate] computes the
 * rest of the key from it, and later uses take the stored result.
 *
 * Two objects are equal only when they are the same object. To find out whether two objects
 * hold the same key, compare their [toSeed] with `equalBytes` of `eukleis-core`.
 *
 * @param K the public keys of the parameter set
 */
// The constructor does not copy seed, so the caller hands over an array that nobody else has, with 64
// bytes.
public abstract class MlKemPrivateKey<K : MlKemPublicKey> internal constructor(
    private val parameters: ParameterSet,
    private val seed: ByteArray,
    newPublicKey: (EncapsulationKey) -> K,
) {
    private val key: DecapsulationKey by lazy { generateKey(parameters, seed) }

    /** The public key that belongs to this private key. */
    public val publicKey: K by lazy { newPublicKey(key.encapsulationKey) }

    /**
     * The 64 bytes that the key was made from: the seeds d and z of FIPS 203, in this order.
     *
     * Each call returns a new array, which the caller can overwrite after use.
     */
    public fun toSeed(): ByteArray = seed.copyOf()

    /**
     * The shared secret that [ciphertext] carries: the 32 bytes that [MlKemPublicKey.encapsulate] of
     * [publicKey] returned together with it.
     *
     * **A wrong [ciphertext] gives no exception.** When someone has changed it, or made it for another
     * key, the result is 32 bytes that nobody else can compute, and they are the same in each call.
     * FIPS 203 does not permit a function to tell this to its caller. So the two parties find out when
     * they use their secrets, for example when one of them decrypts a message of the other.
     *
     * @throws IllegalArgumentException when [ciphertext] does not have the size of a ciphertext: 768
     * bytes for ML-KEM-512, 1088 for ML-KEM-768 and 1568 for ML-KEM-1024
     */
    // @Throws, because without it an exception ends a Swift program that calls the function.
    @Throws(IllegalArgumentException::class)
    public fun decapsulate(ciphertext: ByteArray): ByteArray = key.decapsulate(ciphertext)

    /** A text that names the parameter set and holds no part of the key. */
    final override fun toString(): String = "${parameters.name} private key"
}

/**
 * A copy of [seed], which the caller cannot change or overwrite. Throws an [IllegalArgumentException]
 * unless it has 64 bytes.
 */
internal fun copyOfSeed(parameters: ParameterSet, seed: ByteArray): ByteArray {
    // Before the copy, because an array of another size can hold a part of a key too.
    require(seed.size == PRIVATE_KEY_SEED_SIZE) { "a seed of ${parameters.name} has $PRIVATE_KEY_SEED_SIZE bytes, not ${seed.size}" }
    return seed.copyOf()
}
