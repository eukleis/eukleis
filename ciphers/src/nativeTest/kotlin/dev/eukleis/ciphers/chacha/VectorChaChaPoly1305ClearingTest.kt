package dev.eukleis.ciphers.chacha

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

/** The state of the key stream holds the key. No test covers the stack and the registers that the C code clears. */
class VectorChaChaPoly1305ClearingTest {
    private val nonce = ByteArray(12) { 7 }
    private val plaintext = ByteArray(100) { 7 }
    private val streams = mutableListOf<ChaCha20>()
    private val streamOf = { key: ByteArray, nonce: ByteArray -> ChaCha20(key, nonce).also { streams += it } }
    private val cipher = VectorChaChaPoly1305(nonceSize = 12, key = ByteArray(32) { 7 }, streamOf, processorHasAvx2)

    @Test
    fun encryptClearsItsKeyStream() {
        cipher.encrypt(plaintext, nonce, ByteArray(0))

        assertTheOnlyStreamIsClear()
    }

    @Test
    fun decryptClearsItsKeyStream() {
        val ciphertext = cipher.encrypt(plaintext, nonce, ByteArray(0))
        streams.clear()

        assertContentEquals(plaintext, cipher.decrypt(ciphertext, nonce, ByteArray(0)))

        assertTheOnlyStreamIsClear()
    }

    @Test
    fun decryptClearsItsKeyStreamWhenTheTagIsWrong() {
        val ciphertext = cipher.encrypt(plaintext, nonce, ByteArray(0))
        ciphertext[ciphertext.lastIndex]++
        streams.clear()

        assertNull(cipher.decrypt(ciphertext, nonce, ByteArray(0)))

        assertTheOnlyStreamIsClear()
    }

    private fun assertTheOnlyStreamIsClear() {
        assertContentEquals(IntArray(16), streams.single().state)
    }
}
