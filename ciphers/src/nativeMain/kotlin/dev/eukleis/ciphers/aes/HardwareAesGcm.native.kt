@file:OptIn(ExperimentalForeignApi::class, InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.internal.aes.EUKLEIS_AES_GCM_KEY_SIZE
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_add_key_stream
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_is_available
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_make_key
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_make_tag
import dev.eukleis.ciphers.isRightTag
import dev.eukleis.ciphers.start
import dev.eukleis.core.InternalEukleisApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

// Asked once. On x64, a virtual machine stops at this question, and that took 14 µs for each object.
private val processorHasInstructions = eukleis_aes_gcm_is_available() != 0

internal actual fun hardwareAesGcm(key: ByteArray): AeadAlgorithm? =
    if (processorHasInstructions) HardwareAesGcm(key) else null

/**
 * GCM with the functions of `aes.def`, which call the C code in `aes.h`.
 *
 * An object keeps the round keys and the key of GHASH, and nothing of a message. So several
 * threads can use it at the same time.
 */
private class HardwareAesGcm(key: ByteArray) : AeadAlgorithm {
    private val expandedKey = ByteArray(EUKLEIS_AES_GCM_KEY_SIZE)

    init {
        eukleis_aes_gcm_make_key(key.refTo(0), expandedKey.refTo(0))
    }

    override fun encrypt(result: ByteArray, nonce: ByteArray, associatedData: ByteArray) {
        val size = result.size - TAG_SIZE
        eukleis_aes_gcm_add_key_stream(expandedKey.refTo(0), nonce.refTo(0), nonce.size, result.refTo(0), size)
        tag(nonce, associatedData, result, size).copyInto(result, size)
    }

    override fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean {
        if (!isRightTag(tag(nonce, associatedData, text, text.size), tag)) return false
        eukleis_aes_gcm_add_key_stream(expandedKey.refTo(0), nonce.refTo(0), nonce.size, text.start(), text.size)
        return true
    }

    /** The tag of [associatedData] and of the encrypted bytes, which are the first [size] of [text]. */
    private fun tag(nonce: ByteArray, associatedData: ByteArray, text: ByteArray, size: Int): ByteArray {
        val tag = ByteArray(TAG_SIZE)
        eukleis_aes_gcm_make_tag(
            expandedKey.refTo(0), nonce.refTo(0), nonce.size,
            associatedData.start(), associatedData.size, text.start(), size, tag.refTo(0),
        )
        return tag
    }
}
