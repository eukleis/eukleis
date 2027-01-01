package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.testkit.HeapDump
import dev.eukleis.testkit.hex
import dev.eukleis.testkit.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AesGcmClearingTest {
    private val nonces = listOf(12, 16).map { size -> ByteArray(size) { 7 } }
    private val plaintext = ByteArray(100) { 7 }
    private val streams = mutableListOf<Aes256Ctr>()
    private val cipher = AesGcm(key = ByteArray(32) { 7 }) { aes, firstBlock ->
        Aes256Ctr(aes, firstBlock).also { streams += it }
    }

    @Test
    fun encryptClearsItsKeyStream() {
        for (nonce in nonces) {
            cipher.encrypted(plaintext, nonce, ByteArray(0))

            assertTheOnlyStreamIsClear()
        }
    }

    @Test
    fun decryptClearsItsKeyStream() {
        for (nonce in nonces) {
            val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))
            streams.clear()

            assertContentEquals(plaintext, cipher.decrypted(ciphertext, nonce, ByteArray(0)))

            assertTheOnlyStreamIsClear()
        }
    }

    @Test
    fun decryptClearsItsKeyStreamWhenTheTagIsWrong() {
        for (nonce in nonces) {
            val ciphertext = cipher.encrypted(plaintext, nonce, ByteArray(0))
            ciphertext[ciphertext.lastIndex]++
            streams.clear()

            assertNull(cipher.decrypted(ciphertext, nonce, ByteArray(0)))

            assertTheOnlyStreamIsClear()
        }
    }

    @Test
    fun decryptClearsTheRightTagWhenItGetsAWrongOne() {
        val ciphertext = cipher.encrypted(plaintext, nonces[0], ByteArray(0))
        val forged = ciphertext.copyOf()
        forged[forged.lastIndex]++

        val heap = HeapDump.after { assertNull(cipher.decrypted(forged, nonces[0], ByteArray(0))) }

        // The encrypted bytes are the same, so the right tag is still the one of the ciphertext.
        assertFalse(ciphertext.takeLast(TAG_SIZE) in heap.byteArrays(TAG_SIZE), "the heap holds the right tag")
    }

    // Test case 245 of Wycheproof, whose comment names the hash of the nonce
    @Test
    fun theHashOfANonceIsCleared() {
        val cipher = AesGcm(hex("00112233445566778899aabbccddeeff102132435465768798a9bacbdcedfe0f"))
        val nonce = hex("ecd52120af240e9b4bf3b9d1eeb49434")

        val heap = HeapDump.after { cipher.encrypted(plaintext, nonce, ByteArray(0)) }

        val hash = hex("000102030405060708090a0bffffffff").toList()
        assertFalse(hash in heap.byteArrays(hash.size), "the heap holds the hash of the nonce")
    }

    private fun assertTheOnlyStreamIsClear() {
        assertEquals(mapOf("nextBlock" to 0, "blocks" to 0, "state" to 0), nonZeroElements(streams.single()))
        streams.clear()
    }
}
