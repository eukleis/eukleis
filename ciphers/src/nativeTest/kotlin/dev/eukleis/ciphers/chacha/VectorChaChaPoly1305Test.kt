@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.ChaCha20Poly1305
import dev.eukleis.ciphers.XChaCha20Poly1305
import dev.eukleis.ciphers.decrypted
import dev.eukleis.ciphers.encrypted
import dev.eukleis.ciphers.poly1305.eukleis_poly1305
import dev.eukleis.ciphers.rfc8439Poly1305
import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.refTo

/**
 * Compares the C code with [ChaChaPoly1305]. The tests of the two ciphers run it with the published
 * messages. On x64, each test runs the code with AVX2 and the one without it.
 */
class VectorChaChaPoly1305Test {
    private val random = Random(1)

    // The Kotlin code gives the same results, only slower. So no test of a result notices which one runs.
    @Test
    fun theCiphersUseTheVectors() {
        assertIs<VectorChaChaPoly1305>(ChaCha20Poly1305(ByteArray(32)).algorithm)
        assertIs<VectorChaChaPoly1305>(XChaCha20Poly1305(ByteArray(32)).algorithm)
    }

    // The C code computes 8 blocks of the key stream at a time, which are 512 bytes, and up to 3
    // single blocks at the end. For the tag it takes 4 blocks at a time from 256 bytes on.
    @Test
    fun messagesOfEveryLengthMatch() {
        for (size in 0..1100) assertSame(random.nextBytes(size), associatedData = ByteArray(0))
    }

    @Test
    fun associatedDataOfEveryLengthMatches() {
        for (size in 0..400) assertSame(random.nextBytes(20), associatedData = random.nextBytes(size))
    }

    @Test
    fun longMessagesMatch() {
        repeat(20) { assertSame(random.nextBytes(random.nextInt(100_000)), random.nextBytes(random.nextInt(1000))) }
    }

    // Numbers with many bits that are 1 give the largest sums of products, and the most carries.
    @Test
    fun messagesOfOnesMatch() {
        for (size in listOf(16, 256, 100_000)) assertSame(ByteArray(size) { -1 }, associatedData = ByteArray(size) { -1 })
    }

    @Test
    fun aWrongTagGivesNoText() {
        val cipher = VectorChaChaPoly1305(random.nextBytes(32), ::ChaCha20, processorHasAvx2)
        val nonce = random.nextBytes(12)
        val ciphertext = cipher.encrypted(random.nextBytes(300), nonce, ByteArray(0))
        for (index in ciphertext.indices) {
            ciphertext[index]++
            assertNull(cipher.decrypted(ciphertext, nonce, ByteArray(0)), "byte $index")
            ciphertext[index]--
        }
        assertNotNull(cipher.decrypted(ciphertext, nonce, ByteArray(0)))
    }

    @Test
    fun theTagsOfRfc8439Match() {
        var count = 0
        rfc8439Poly1305.forEachCase({ it.bytes("Text").size % 16 == 0 }) { case ->
            assertEquals(case["Tag"], poly1305(case.bytes("Key"), case.bytes("Text")))
            count++
        }
        assertEquals(8, count)
    }

    // At the end, the limbs can hold a number from p on, or the second one can have a bit too many.
    // A random text comes near either once in more than 2^30 times. Python's integers gave these texts
    // and their tags.
    @Test
    fun theTagsOfTheLargestNumbersMatch() {
        val s = "0102030405060708090a0b0c0d0e0f10"
        val cases = listOf(
            Case("p - 1", "f5b165024858b701dc6af108303e610d", "c4bb86c3d1c427103c344c4189eb2f1e827302c53b1bf3dce4a09a9bc2e8413e", "fb01030405060708090a0b0c0d0e0f10"),
            Case("p", "7bd5d40e446fce02a0d811036010e508", "1bcccea696762e6116c6e9c92d99bf35b15ac23ec9fb58474d17b60aca89cf4c", s),
            Case("2^130 - 1", "85c9240358716404a4058a00581a2202", "2de50472433d2e44fed8b6b8357e44cdf64930a716f098c03df728ffd780f0d0", "0502030405060708090a0b0c0d0e0f10"),
            Case("2^130", "57afd608bc27f00ae034240ecc21650e", "58af22ccbd6c7f67757b106aafa12caa9f5df930267da34db521467b28312aa2", "0602030405060708090a0b0c0d0e0f10"),
            Case("2^44 in the second limb", "98364a0cd0d3fb0d4c137e0cd4b9fa01", "a77afab3d84b9dc66b1aabac50b0fbbcfac0533706505c3a22e2ac5bd75fb538", "0802030405060708090a0b453d0e0f10"),
        )
        for (case in cases) assertEquals(case.tag, poly1305(hex(case.r + s), hex(case.text)), "the limbs hold ${case.number}")
    }

    private class Case(val number: String, val r: String, val text: String, val tag: String)

    private fun poly1305(key: ByteArray, text: ByteArray): String {
        val tag = ByteArray(16)
        eukleis_poly1305(key.refTo(0), text.refTo(0), text.size, tag.refTo(0))
        return bytesToHex(tag)
    }

    /** Encrypts and decrypts [text] under a new key. */
    private fun assertSame(text: ByteArray, associatedData: ByteArray) {
        val key = random.nextBytes(32)
        val nonce = random.nextBytes(12)
        val expected = bytesToHex(ChaChaPoly1305(key, ::ChaCha20).encrypted(text, nonce, associatedData))
        for (usesAvx2 in setOf(false, processorHasAvx2)) {
            val case = "${text.size} bytes, ${associatedData.size} bytes of associated data, AVX2 $usesAvx2, key ${bytesToHex(key)}"
            val cipher = VectorChaChaPoly1305(key, ::ChaCha20, usesAvx2)
            val ciphertext = cipher.encrypted(text, nonce, associatedData)
            assertEquals(expected, bytesToHex(ciphertext), case)
            assertEquals(bytesToHex(text), bytesToHex(assertNotNull(cipher.decrypted(ciphertext, nonce, associatedData), case)), case)
        }
    }
}
