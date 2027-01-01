package dev.eukleis.ciphers

import dev.eukleis.ciphers.aes.AesGcm
import dev.eukleis.ciphers.aes.hardwareAesGcm

/**
 * AES-256 in Galois/Counter Mode, which NIST SP 800-38D defines: a key of 32 bytes, a nonce of 12
 * bytes and a tag of 16 bytes.
 *
 * NIST recommends nonces of 12 bytes. If the other party uses longer ones, pass the range of their
 * sizes to the constructor. `Aes256Gcm(key, nonceSizes = 12..16)` takes nonces of 12 to 16 bytes.
 *
 * With random nonces, encrypt at most 2^32 messages under one key. NIST SP
 * 800-38D sets that limit: up to it, the probability that two messages get the same nonce stays
 * below 2^-32. Once a nonce has more than 12 bytes, the limit holds for all messages under the key,
 * also when the nonces are not random. [XChaCha20Poly1305] has no such limit.
 *
 * Keys of 16 and 24 bytes, nonces of fewer than 12 bytes, and tags of other sizes are not supported.
 *
 * On native targets, the class uses the AES instructions of the processor when there are some. From
 * Android 11 on, it calls the cipher of the system, which does so too, for most messages of 512 bytes
 * or more. The results are the same as those of the Kotlin code, which runs everywhere else.
 *
 * @constructor Makes a cipher for [key], which has 32 bytes, and for nonces of each size in
 * [nonceSizes]. Make the range no wider than the other party needs: [encrypt] notices another array
 * in the place of the nonce only by its size. The object keeps a copy of the key, so the caller can
 * overwrite the array afterwards. Throws an [IllegalArgumentException] for a key of another size, and
 * for a range that is empty or starts below 12.
 */
public class Aes256Gcm
// Without @Throws, the exception for a key of another size ends a Swift program.
@Throws(IllegalArgumentException::class)
constructor(key: ByteArray, nonceSizes: IntRange) : Aead(requireNonceSizes(nonceSizes), aesGcm(key)) {
    /**
     * Makes a cipher for [key], which has 32 bytes, and for nonces of [NONCE_SIZE] bytes. The object
     * keeps a copy of the key, so the caller can overwrite the array afterwards. Throws an
     * [IllegalArgumentException] for a key of another size.
     */
    @Throws(IllegalArgumentException::class)
    public constructor(key: ByteArray) : this(key, NONCE_SIZE..NONCE_SIZE)

    public companion object {
        /** The number of bytes in a key. */
        public const val KEY_SIZE: Int = 32

        /** The number of bytes in a nonce, unless the constructor gets other sizes. */
        public const val NONCE_SIZE: Int = 12

        /** The number of bytes in a tag. */
        public const val TAG_SIZE: Int = 16
    }
}

private fun requireNonceSizes(nonceSizes: IntRange): IntRange {
    require(!nonceSizes.isEmpty()) { "the range $nonceSizes has no size for a nonce" }
    require(nonceSizes.first >= Aes256Gcm.NONCE_SIZE) { "a nonce has at least ${Aes256Gcm.NONCE_SIZE} bytes, not ${nonceSizes.first}" }
    return nonceSizes
}

/** The version of the algorithm for this processor. It is internal for a test. */
internal fun aesGcm(key: ByteArray): AeadAlgorithm {
    requireKeySize(key, Aes256Gcm.KEY_SIZE)
    return hardwareAesGcm(key) ?: AesGcm(key)
}
