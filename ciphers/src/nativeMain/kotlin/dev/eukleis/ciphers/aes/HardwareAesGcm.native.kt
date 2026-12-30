@file:OptIn(ExperimentalForeignApi::class, InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.aes.instructions.EUKLEIS_AES_GCM_KEY_SIZE
import dev.eukleis.ciphers.aes.instructions.eukleis_aes_gcm_add_key_stream
import dev.eukleis.ciphers.aes.instructions.eukleis_aes_gcm_is_available
import dev.eukleis.ciphers.aes.instructions.eukleis_aes_gcm_make_key
import dev.eukleis.ciphers.aes.instructions.eukleis_aes_gcm_make_tag
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.equalBytes
import kotlinx.cinterop.CValuesRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

// Asked once. On x64, a virtual machine stops at this question, and that took 14 µs for each object.
private val processorHasInstructions = eukleis_aes_gcm_is_available() != 0

internal actual fun hardwareAesGcm(nonceSize: Int, key: ByteArray): AeadAlgorithm? =
    if (processorHasInstructions) HardwareAesGcm(nonceSize, key) else null

/**
 * GCM with the functions of `aes.def`, which holds the C code.
 *
 * An object keeps the round keys and the key of GHASH, and nothing of a message. So several
 * threads can use it at the same time.
 */
private class HardwareAesGcm(override val nonceSize: Int, key: ByteArray) : AeadAlgorithm {
    private val expandedKey = ByteArray(EUKLEIS_AES_GCM_KEY_SIZE)

    init {
        eukleis_aes_gcm_make_key(key.refTo(0), expandedKey.refTo(0))
    }

    override fun encrypt(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray {
        val result = plaintext.copyOf(plaintext.size + TAG_SIZE)
        eukleis_aes_gcm_add_key_stream(expandedKey.refTo(0), nonce.refTo(0), result.refTo(0), plaintext.size)
        tag(nonce, associatedData, result, plaintext.size).copyInto(result, plaintext.size)
        return result
    }

    override fun decrypt(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray? {
        val size = ciphertext.size - TAG_SIZE
        val text = ciphertext.copyOf(size)
        val tag = ciphertext.copyOfRange(size, ciphertext.size)

        if (!equalBytes(tag(nonce, associatedData, text, size), tag)) return null
        // Only after the check, so that text never holds plaintext that nobody authenticated.
        eukleis_aes_gcm_add_key_stream(expandedKey.refTo(0), nonce.refTo(0), text.start(), size)
        return text
    }

    /** The tag of [associatedData] and of the encrypted bytes, which are the first [size] of [text]. */
    private fun tag(nonce: ByteArray, associatedData: ByteArray, text: ByteArray, size: Int): ByteArray {
        val tag = ByteArray(TAG_SIZE)
        eukleis_aes_gcm_make_tag(
            expandedKey.refTo(0), nonce.refTo(0), associatedData.start(), associatedData.size, text.start(), size, tag.refTo(0),
        )
        return tag
    }
}

/** The address of the first byte. An empty array has none, and [refTo] throws for it. */
private fun ByteArray.start(): CValuesRef<*>? = if (isEmpty()) null else refTo(0)
