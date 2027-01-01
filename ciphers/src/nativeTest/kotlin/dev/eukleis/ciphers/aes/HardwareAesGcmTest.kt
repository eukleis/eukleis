package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.aesGcm
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.core.bytesToHex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Compares the C code with [AesGcm]. [Aes256GcmTest][dev.eukleis.ciphers.Aes256GcmTest] runs it with the published messages. */
class HardwareAesGcmTest {
    private val random = Random(1)
    private val key = random.nextBytes(32)
    private val kotlin = AesGcm(key)

    // Every processor that runs these tests has the instructions. If this fails, the check for them is wrong.
    private val hardware = assertNotNull(hardwareAesGcm(key))

    // The Kotlin code gives the same results, only slower. So no test of a result notices which one runs.
    @Test
    fun aes256GcmUsesTheInstructions() {
        assertEquals(hardware::class, aesGcm(key)::class)
    }

    // The C code computes 8 blocks at a time, which are 128 bytes, and then single blocks. No test
    // has a text of 512 MiB or more, whose size in bits does not fit into 32 bits.
    @Test
    fun messagesOfEveryLengthMatch() {
        for (size in 0..300) assertSame(random.nextBytes(size), associatedData = ByteArray(0))
    }

    @Test
    fun associatedDataOfEveryLengthMatches() {
        for (size in 0..300) assertSame(random.nextBytes(20), associatedData = random.nextBytes(size))
    }

    @Test
    fun noncesOfEveryLengthMatch() {
        assertSame(random.nextBytes(20), associatedData = random.nextBytes(20), nonceSizes = 12..300)
    }

    @Test
    fun longMessagesMatch() {
        repeat(20) { assertSame(random.nextBytes(random.nextInt(100_000)), random.nextBytes(random.nextInt(1000))) }
    }

    @Test
    fun otherKeysMatch() {
        for (nonceSize in listOf(12, 16)) repeat(200) {
            val key = random.nextBytes(32)
            val nonce = random.nextBytes(nonceSize)
            val text = random.nextBytes(200)
            val expected = AesGcm(key).encrypted(text, nonce, text)
            val hardware = assertNotNull(hardwareAesGcm(key))
            assertEquals(bytesToHex(expected), bytesToHex(hardware.encrypted(text, nonce, text)), bytesToHex(key))
        }
    }

    @Test
    fun aWrongTagGivesNoText() {
        val nonce = random.nextBytes(12)
        val ciphertext = hardware.encrypted(random.nextBytes(200), nonce, ByteArray(0))
        for (index in ciphertext.indices) {
            ciphertext[index]++
            assertNull(hardware.decrypted(ciphertext, nonce, ByteArray(0)), "byte $index")
            ciphertext[index]--
        }
        assertNotNull(hardware.decrypted(ciphertext, nonce, ByteArray(0)))
    }

    private fun assertSame(text: ByteArray, associatedData: ByteArray, nonceSizes: Iterable<Int> = listOf(12, 16)) {
        for (nonceSize in nonceSizes) {
            val nonce = random.nextBytes(nonceSize)
            val sizes = "${text.size} bytes, ${associatedData.size} bytes of associated data, and a nonce of $nonceSize bytes"
            val ciphertext = hardware.encrypted(text, nonce, associatedData)
            assertEquals(bytesToHex(kotlin.encrypted(text, nonce, associatedData)), bytesToHex(ciphertext), sizes)
            assertEquals(bytesToHex(text), bytesToHex(assertNotNull(hardware.decrypted(ciphertext, nonce, associatedData), sizes)), sizes)
        }
    }
}
