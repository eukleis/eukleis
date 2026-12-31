package dev.eukleis.ciphers

import dev.eukleis.ciphers.chacha.fastestChaChaPoly1305
import dev.eukleis.ciphers.chacha.xChaCha20

/**
 * XChaCha20-Poly1305, which the IETF draft `draft-irtf-cfrg-xchacha` defines: a key of 32 bytes,
 * a nonce of 24 bytes and a tag of 16 bytes.
 *
 * It is the cipher to pick when nothing prescribes another. A random nonce of 24 bytes does not
 * repeat in practice: after 2^64 messages under one key, the probability that two of them got
 * the same nonce is still below 2^-64. So random nonces set no limit on the number of messages.
 *
 * @constructor Makes a cipher for [key], which has 32 bytes. The object keeps a copy of the key,
 * so the caller can overwrite the array afterwards. Throws an [IllegalArgumentException] for a
 * key of another size.
 */
public class XChaCha20Poly1305
// Without @Throws, the exception for a key of another size ends a Swift program.
@Throws(IllegalArgumentException::class)
constructor(key: ByteArray) : Aead(NONCE_SIZE, fastestChaChaPoly1305(copyOfKey(key, KEY_SIZE), ::xChaCha20)) {
    public companion object {
        /** The number of bytes in a key. */
        public const val KEY_SIZE: Int = 32

        /** The number of bytes in a nonce. */
        public const val NONCE_SIZE: Int = 24

        /** The number of bytes in a tag. */
        public const val TAG_SIZE: Int = 16
    }
}
