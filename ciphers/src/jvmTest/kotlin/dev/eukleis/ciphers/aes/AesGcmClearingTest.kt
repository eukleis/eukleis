package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.ciphers.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AesGcmClearingTest {
    private val nonce = ByteArray(12)
    private val plaintext = ByteArray(100) { 7 }
    private val streams = mutableListOf<Aes256Ctr>()
    private val cipher = AesGcm(key = ByteArray(32) { 7 }) { aes, nonce ->
        Aes256Ctr(aes, nonce).also { streams += it }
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

    private fun assertTheOnlyStreamIsClear() {
        assertEquals(mapOf("nonceColumns" to 0, "blocks" to 0, "state" to 0), nonZeroElements(streams.single()))
    }
}
