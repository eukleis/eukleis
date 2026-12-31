package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.testkit.HeapDump
import dev.eukleis.testkit.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ChaChaPoly1305ClearingTest {
    private val nonce = ByteArray(12) { 7 }
    private val plaintext = ByteArray(100) { 7 }
    private val streams = mutableListOf<ChaCha20>()
    private val cipher = ChaChaPoly1305(key = ByteArray(32) { 7 }) { key, nonce ->
        ChaCha20(key, nonce).also { streams += it }
    }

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

    @Test
    fun decryptClearsTheRightTagWhenItGetsAWrongOne() {
        val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))
        val forged = ciphertext.copyOf()
        forged[forged.lastIndex]++

        val heap = HeapDump.after { assertNull(cipher.decrypted(forged, nonce, ByteArray(0))) }

        // The encrypted bytes are the same, so the right tag is still the one of the ciphertext.
        assertFalse(ciphertext.takeLast(TAG_SIZE) in heap.byteArrays(TAG_SIZE), "the heap holds the right tag")
    }

    private fun assertTheOnlyStreamIsClear() {
        assertEquals(mapOf("state" to 0, "block" to 0), nonZeroElements(streams.single()))
    }
}
