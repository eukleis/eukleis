package dev.eukleis.ciphers

import dev.eukleis.ciphers.aes.AesGcm
import dev.eukleis.ciphers.aes.hardwareAesGcm

/**
 * AES-256 in Galois/Counter Mode, which NIST SP 800-38D defines: a key of 32 bytes, a nonce of 12
 * bytes and a tag of 16 bytes.
 *
 * With random nonces, encrypt at most 2^32 messages under one key. NIST SP
 * 800-38D sets that limit: up to it, the probability that two messages get the same nonce stays
 * below 2^-32. [XChaCha20Poly1305] has a longer nonce and no such limit.
 *
 * Keys of 16 and 24 bytes, and nonces and tags of other sizes, are not supported.
 *
 * On native targets, the class uses the AES instructions of the processor when there are some. The
 * results are the same as those of the Kotlin code, which all other targets use.
 *
 * @constructor Makes a cipher for [key], which has 32 bytes. The object keeps a copy of the key,
 * so the caller can overwrite the array afterwards. Throws an [IllegalArgumentException] for a
 * key of another size.
 */
public class Aes256Gcm
// Without @Throws, the exception for a key of another size ends a Swift program.
@Throws(IllegalArgumentException::class)
constructor(key: ByteArray) : Aead(aesGcm(key)) {
    public companion object {
        /** The number of bytes in a key. */
        public const val KEY_SIZE: Int = 32

        /** The number of bytes in a nonce. */
        public const val NONCE_SIZE: Int = 12

        /** The number of bytes in a tag. */
        public const val TAG_SIZE: Int = 16
    }
}

/** The version of the algorithm for this processor. It is internal for a test. */
internal fun aesGcm(key: ByteArray): AeadAlgorithm {
    requireKeySize(key, Aes256Gcm.KEY_SIZE)
    return hardwareAesGcm(Aes256Gcm.NONCE_SIZE, key) ?: AesGcm(Aes256Gcm.NONCE_SIZE, key)
}
