package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.core.bytesToHex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Compares a faster version of the algorithm with [AesGcm], the Kotlin code. A target that has such a
 * version has a test class for it. [Aes256GcmVectorsTest][dev.eukleis.ciphers.Aes256GcmVectorsTest]
 * runs it with the published messages.
 */
abstract class FastAesGcmTest internal constructor(private val fastOf: (key: ByteArray) -> AeadAlgorithm) {
    private val random = Random(1)
    private val key = random.nextBytes(32)
    private val kotlin = AesGcm(key)
    private val fast = fastOf(key)

    // The C code of native targets computes 8 blocks at a time, which are 128 bytes, and then single blocks. No test
    // has a text of 512 MiB or more, whose size in bits does not fit into 32 bits.
    @Test
    fun messagesOfEveryLengthMatch() {
        for (size in 0..300) assertSameBytes(random.nextBytes(size), associatedData = ByteArray(0))
    }

    @Test
    fun associatedDataOfEveryLengthMatches() {
        for (size in 0..300) assertSameBytes(random.nextBytes(20), associatedData = random.nextBytes(size))
    }

    @Test
    fun noncesOfEveryLengthMatch() {
        assertSameBytes(random.nextBytes(20), associatedData = random.nextBytes(20), nonceSizes = 12..300)
    }

    @Test
    fun longMessagesMatch() {
        repeat(20) { assertSameBytes(random.nextBytes(random.nextInt(100_000)), random.nextBytes(random.nextInt(1000))) }
    }

    @Test
    fun otherKeysMatch() {
        for (nonceSize in listOf(12, 16)) repeat(200) {
            val key = random.nextBytes(32)
            val nonce = random.nextBytes(nonceSize)
            val text = random.nextBytes(200)
            val expected = AesGcm(key).encrypted(text, nonce, text)
            assertEquals(bytesToHex(expected), bytesToHex(fastOf(key).encrypted(text, nonce, text)), bytesToHex(key))
        }
    }

    @Test
    fun aWrongTagGivesNoText() {
        for (nonceSize in listOf(12, 16)) {
            val nonce = random.nextBytes(nonceSize)
            val ciphertext = fast.encrypted(random.nextBytes(200), nonce, ByteArray(0))
            for (index in ciphertext.indices) {
                ciphertext[index]++
                assertNull(fast.decrypted(ciphertext, nonce, ByteArray(0)), "byte $index, and a nonce of $nonceSize bytes")
                ciphertext[index]--
            }
            assertNotNull(fast.decrypted(ciphertext, nonce, ByteArray(0)))
        }
    }

    private fun assertSameBytes(text: ByteArray, associatedData: ByteArray, nonceSizes: Iterable<Int> = listOf(12, 16)) {
        for (nonceSize in nonceSizes) {
            val nonce = random.nextBytes(nonceSize)
            val sizes = "${text.size} bytes, ${associatedData.size} bytes of associated data, and a nonce of $nonceSize bytes"
            val ciphertext = fast.encrypted(text, nonce, associatedData)
            assertEquals(bytesToHex(kotlin.encrypted(text, nonce, associatedData)), bytesToHex(ciphertext), sizes)
            assertEquals(bytesToHex(text), bytesToHex(assertNotNull(fast.decrypted(ciphertext, nonce, associatedData), sizes)), sizes)
        }
    }
}
