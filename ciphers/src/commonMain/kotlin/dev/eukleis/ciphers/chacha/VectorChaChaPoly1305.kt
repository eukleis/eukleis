package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.AeadAlgorithm

/**
 * The same algorithm as [ChaChaPoly1305], computed with the vectors of the processor (SIMD). Null
 * when Kotlin cannot use them.
 *
 * Only Kotlin/Native has it, because it can call C. The parameters are those of [ChaChaPoly1305].
 */
internal expect fun vectorChaChaPoly1305(
    nonceSize: Int,
    key: ByteArray,
    streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
): AeadAlgorithm?

/** The fastest form of [ChaChaPoly1305] on this target. */
internal fun fastestChaChaPoly1305(
    nonceSize: Int,
    key: ByteArray,
    streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
): AeadAlgorithm = vectorChaChaPoly1305(nonceSize, key, streamOf) ?: ChaChaPoly1305(nonceSize, key, streamOf)
