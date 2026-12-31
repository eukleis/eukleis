@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.isRightTag
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeLongLE

/**
 * The cipher that section 2.8 of RFC 8439 builds from ChaCha20 and Poly1305.
 *
 * @param key 32 bytes. The object does not copy them.
 * @param streamOf makes the key stream for a key and a nonce, from block 0 on. This and the size
 * of the nonce are all that differs between ChaCha20-Poly1305 and XChaCha20-Poly1305.
 */
internal class ChaChaPoly1305(
    private val key: ByteArray,
    private val streamOf: (key: ByteArray, nonce: ByteArray) -> ChaCha20,
) : AeadAlgorithm {
    override fun encrypt(result: ByteArray, nonce: ByteArray, associatedData: ByteArray) {
        val size = result.size - TAG_SIZE
        val stream = streamOf(key, nonce)
        val poly1305 = poly1305(stream)
        stream.xor(result, size)
        stream.clear()
        tag(poly1305, associatedData, result, size).copyInto(result, size)
    }

    override fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean {
        val stream = streamOf(key, nonce)
        val isValid = isRightTag(tag(poly1305(stream), associatedData, text, text.size), tag)
        if (isValid) stream.xor(text)
        stream.clear()
        return isValid
    }

    /** Poly1305 with the first 32 bytes of the next block of [stream] as its key. The RFC uses block 0. */
    private fun poly1305(stream: ChaCha20): Poly1305 {
        val block = ByteArray(BLOCK_SIZE)
        stream.xor(block)
        val poly1305 = Poly1305(block)
        block.fill(0)
        return poly1305
    }

    /** The tag of [associatedData], the encrypted bytes, which are the first [size] of [text], and both sizes. */
    private fun tag(poly1305: Poly1305, associatedData: ByteArray, text: ByteArray, size: Int): ByteArray {
        val sizes = ByteArray(16)
        sizes.writeLongLE(0, associatedData.size.toLong())
        sizes.writeLongLE(8, size.toLong())
        poly1305.update(associatedData)
        poly1305.update(text, size)
        poly1305.update(sizes)
        return poly1305.digest()
    }
}
