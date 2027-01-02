@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.internal.aes.EUKLEIS_AES_GCM_KEY_SIZE
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_add_key_stream
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_make_key
import dev.eukleis.ciphers.internal.aes.eukleis_aes_gcm_make_tag
import dev.eukleis.testkit.Buffer
import dev.eukleis.testkit.leftoversOf
import dev.eukleis.testkit.noLeftovers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.ExperimentalForeignApi

/** The C code leaves nothing on the stack or in the vector registers that depends on the key, the nonce or the text. */
class HardwareAesGcmClearingTest {
    private val expandedKey = Buffer(EUKLEIS_AES_GCM_KEY_SIZE)
    private val nonce = Buffer(300)
    private val text = Buffer(300)

    // The C code computes 8 blocks at a time, which are 128 bytes, and then single blocks and a part of one.
    private val sizes = listOf(20, 300)
    private val nonceSizes = listOf(12) + sizes

    @Test
    fun makeKeyLeavesNothing() {
        val key = Buffer(32)
        assertEquals(noLeftovers, leftoversOf(key) { eukleis_aes_gcm_make_key(key.start, expandedKey.start) })
    }

    @Test
    fun addKeyStreamLeavesNothing() {
        for (nonceSize in nonceSizes) for (size in sizes) {
            val leftovers = leftoversOf(expandedKey, nonce, text) {
                eukleis_aes_gcm_add_key_stream(expandedKey.start, nonce.start, nonceSize, text.start, size)
            }
            assertEquals(noLeftovers, leftovers, "$size bytes, and a nonce of $nonceSize bytes")
        }
    }

    @Test
    fun makeTagLeavesNothing() {
        val tag = Buffer(16)
        for (nonceSize in nonceSizes) for (size in sizes) {
            val leftovers = leftoversOf(expandedKey, nonce, text) {
                eukleis_aes_gcm_make_tag(expandedKey.start, nonce.start, nonceSize, text.start, size, text.start, size, tag.start)
            }
            assertEquals(noLeftovers, leftovers, "$size bytes, and a nonce of $nonceSize bytes")
        }
    }
}
