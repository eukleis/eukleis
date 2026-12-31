@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.Buffer
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_add_key_stream
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_poly1305_encrypt
import dev.eukleis.ciphers.internal.chacha.eukleis_chacha20_poly1305_make_tag
import dev.eukleis.ciphers.leftoversOf
import dev.eukleis.ciphers.noLeftovers
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The cipher overwrites the state of its key stream, which holds the key. The C code leaves nothing
 * on the stack or in the vector registers that depends on this state or on the text.
 */
class VectorChaChaPoly1305ClearingTest {
    private val nonce = ByteArray(12) { 7 }
    private val plaintext = ByteArray(100) { 7 }
    private val streams = mutableListOf<ChaCha20>()
    private val streamOf = { key: ByteArray, nonce: ByteArray -> ChaCha20(key, nonce).also { streams += it } }
    private val cipher = VectorChaChaPoly1305(key = ByteArray(32) { 7 }, streamOf, processorHasAvx2)

    private val state = Buffer(64)
    private val text = Buffer(1000 + 16)

    // The C code computes single blocks for the first length. For the second one, it also computes 8
    // blocks of the key stream at a time, and 4 blocks for the tag.
    private val sizes = listOf(100, 1000)
    private val avx2Choices = if (processorHasAvx2) listOf(0, 1) else listOf(0)

    @Test
    fun encryptClearsItsKeyStream() {
        cipher.encrypted(plaintext, nonce, ByteArray(0))

        assertTheOnlyStreamIsClear()
    }

    @Test
    fun decryptClearsItsKeyStream() {
        val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))
        streams.clear()

        assertContentEquals(plaintext, cipher.decrypted(ciphertext, nonce, ByteArray(0)))

        assertTheOnlyStreamIsClear()
    }

    @Test
    fun decryptClearsItsKeyStreamWhenTheTagIsWrong() {
        val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))
        ciphertext[ciphertext.lastIndex]++
        streams.clear()

        assertNull(cipher.decrypted(ciphertext, nonce, ByteArray(0)))

        assertTheOnlyStreamIsClear()
    }

    private fun assertTheOnlyStreamIsClear() {
        assertContentEquals(IntArray(16), streams.single().state)
    }

    @Test
    fun addKeyStreamLeavesNothing() {
        for (size in sizes) for (useAvx2 in avx2Choices) {
            val leftovers = leftoversOf(state, text) {
                eukleis_chacha20_add_key_stream(state.start, text.start, size, useAvx2)
            }
            assertEquals(noLeftovers, leftovers, "$size bytes, AVX2 $useAvx2")
        }
    }

    @Test
    fun makeTagLeavesNothing() {
        val tag = Buffer(16)
        for (size in sizes) {
            val leftovers = leftoversOf(state, text) {
                eukleis_chacha20_poly1305_make_tag(state.start, text.start, size, text.start, size, tag.start)
            }
            assertEquals(noLeftovers, leftovers, "$size bytes")
        }
    }

    @Test
    fun encryptLeavesNothing() {
        val associatedData = Buffer(20)
        for (size in sizes) for (useAvx2 in avx2Choices) {
            val leftovers = leftoversOf(state, associatedData, text) {
                eukleis_chacha20_poly1305_encrypt(state.start, associatedData.start, 20, text.start, size, useAvx2)
            }
            assertEquals(noLeftovers, leftovers, "$size bytes, AVX2 $useAvx2")
        }
    }
}
