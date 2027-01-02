package dev.eukleis.pq

import dev.eukleis.core.bytesToHex
import dev.eukleis.core.randomBytes
import dev.eukleis.pq.mlkem.EncapsulationKey
import dev.eukleis.pq.mlkem.SEED_SIZE

/**
 * A public key of ML-KEM: what the public keys of the three parameter sets share. FIPS 203 calls it an
 * encapsulation key.
 *
 * The first use of [encapsulate] computes a matrix from the key, and later uses take the stored one. So
 * keep the object when you need it again. The matrix takes 2 KiB for ML-KEM-512, 4.5 KiB for
 * ML-KEM-768 and 8 KiB for ML-KEM-1024.
 *
 * Two public keys are equal when they have the same bytes.
 */
public abstract class MlKemPublicKey internal constructor(private val key: EncapsulationKey) {
    /** The key as bytes: 800 for ML-KEM-512, 1184 for ML-KEM-768 and 1568 for ML-KEM-1024. */
    public fun toBytes(): ByteArray = key.bytes.copyOf()

    /**
     * Makes a new secret of 32 bytes, and the ciphertext that carries it to the owner of the private
     * key.
     *
     * The secret comes from 32 bytes of `randomBytes` of `eukleis-core`. It can serve as a key, and a
     * protocol that needs several keys, or keys for a purpose, derives them from it with `hkdfSha256` of
     * `eukleis-hashes`.
     *
     * The ciphertext does not tell who made it. Anyone with this public key can make one.
     *
     * @throws IllegalStateException when the platform has no secure random source
     */
    // @Throws, because without it an exception ends a Swift program that calls the function.
    @Throws(IllegalStateException::class)
    public fun encapsulate(): Encapsulation {
        val message = randomBytes(SEED_SIZE)
        val encapsulation = key.encapsulate(message)
        message.fill(0)
        return encapsulation
    }

    /** Whether [other] is a public key of ML-KEM with the same bytes. */
    // Keys of two parameter sets never have the same bytes, because their sizes differ.
    final override fun equals(other: Any?): Boolean = other is MlKemPublicKey && key.bytes.contentEquals(other.key.bytes)

    final override fun hashCode(): Int = key.bytes.contentHashCode()

    /** A text with the name of the parameter set and the bytes of the key in hex digits. */
    final override fun toString(): String = "${key.parameters.name} public key ${bytesToHex(key.bytes)}"
}
