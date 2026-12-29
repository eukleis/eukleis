package dev.eukleis.ciphers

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
 * @constructor Makes a cipher for [key], which has 32 bytes. The object keeps a copy of the key,
 * so the caller can overwrite the array afterwards. Throws an [IllegalArgumentException] for a
 * key of another size.
 */
public class Aes256Gcm
// Without @Throws, the exception for a key of another size ends a Swift program.
@Throws(IllegalArgumentException::class)
constructor(key: ByteArray) : Aead(aes256Gcm(key)) {
    public companion object {
        /** The number of bytes in a key. */
        public const val KEY_SIZE: Int = 32

        /** The number of bytes in a nonce. */
        public const val NONCE_SIZE: Int = 12

        /** The number of bytes in a tag. */
        public const val TAG_SIZE: Int = 16
    }
}

// A stub until AES-256-GCM has its code. The constructor calls it, so the constructor throws.
private fun aes256Gcm(key: ByteArray): AeadAlgorithm = TODO()
