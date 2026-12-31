package dev.eukleis.ciphers

import dev.eukleis.ciphers.chacha.ChaCha20
import dev.eukleis.ciphers.chacha.fastestChaChaPoly1305

/**
 * ChaCha20-Poly1305, which RFC 8439 defines: a key of 32 bytes, a nonce of 12 bytes and a tag of
 * 16 bytes.
 *
 * With random nonces, encrypt at most 2^32 messages under one key. Up to that
 * number, the probability that two messages get the same nonce stays below 2^-32.
 * [XChaCha20Poly1305] has a longer nonce and no such limit.
 *
 * @constructor Makes a cipher for [key], which has 32 bytes. The object keeps a copy of the key,
 * so the caller can overwrite the array afterwards. Throws an [IllegalArgumentException] for a
 * key of another size.
 */
public class ChaCha20Poly1305
// Without @Throws, the exception for a key of another size ends a Swift program.
@Throws(IllegalArgumentException::class)
constructor(key: ByteArray) : Aead(NONCE_SIZE, fastestChaChaPoly1305(copyOfKey(key, KEY_SIZE), ::ChaCha20)) {
    public companion object {
        /** The number of bytes in a key. */
        public const val KEY_SIZE: Int = 32

        /** The number of bytes in a nonce. */
        public const val NONCE_SIZE: Int = 12

        /** The number of bytes in a tag. */
        public const val TAG_SIZE: Int = 16
    }
}
