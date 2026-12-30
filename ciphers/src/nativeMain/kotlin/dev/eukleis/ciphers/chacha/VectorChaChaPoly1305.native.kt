@file:OptIn(ExperimentalForeignApi::class, InternalEukleisApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_add_key_stream
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_has_avx2
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_poly1305_encrypt
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_poly1305_make_tag
import dev.eukleis.ciphers.start
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.equalBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

/** Whether an x64 processor has AVX2, which computes with twice as many bytes at a time as SSE2. */
internal val processorHasAvx2: Boolean = eukleis_chacha20_has_avx2() != 0

internal actual fun vectorChaChaPoly1305(
    nonceSize: Int,
    key: ByteArray,
    streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
): AeadAlgorithm? = VectorChaChaPoly1305(nonceSize, key, streamOf, processorHasAvx2)

/**
 * ChaCha20-Poly1305 with the functions of `chacha.def`, which call the C code in `chacha.h`.
 *
 * @param streamOf makes the state of the key stream. The C code computes the stream itself.
 * @param usesAvx2 whether the C code uses AVX2. Without it, the code runs on every processor.
 */
internal class VectorChaChaPoly1305(
    override val nonceSize: Int,
    private val key: ByteArray,
    private val streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
    usesAvx2: Boolean,
) : AeadAlgorithm {
    private val useAvx2 = if (usesAvx2) 1 else 0

    override fun encrypt(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray {
        // Before the key stream, for the same reason as in ChaChaPoly1305
        val result = plaintext.copyOf(plaintext.size + TAG_SIZE)
        val stream = streamOf(key, nonce)
        eukleis_chacha20_poly1305_encrypt(
            stream.state.refTo(0), associatedData.start(), associatedData.size, result.refTo(0), plaintext.size, useAvx2,
        )
        stream.clear()
        return result
    }

    override fun decrypt(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray? {
        val size = ciphertext.size - TAG_SIZE
        val text = ciphertext.copyOf(size)
        val tag = ciphertext.copyOfRange(size, ciphertext.size)

        val stream = streamOf(key, nonce)
        val expected = ByteArray(TAG_SIZE)
        eukleis_chacha20_poly1305_make_tag(
            stream.state.refTo(0), associatedData.start(), associatedData.size, text.start(), size, expected.refTo(0),
        )
        val isValid = equalBytes(expected, tag)
        // Only after the check, so that text never holds plaintext that nobody authenticated.
        if (isValid) eukleis_chacha20_add_key_stream(stream.state.refTo(0), text.start(), size, useAvx2)
        stream.clear()
        return if (isValid) text else null
    }
}
