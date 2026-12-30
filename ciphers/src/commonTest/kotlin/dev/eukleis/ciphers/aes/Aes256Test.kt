@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.aes256GfSbox
import dev.eukleis.ciphers.aes256KeySbox
import dev.eukleis.ciphers.aes256VarKey
import dev.eukleis.ciphers.aes256VarTxt
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.bytesToHex
import dev.eukleis.core.readIntLE
import dev.eukleis.core.writeIntLE
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

class Aes256Test {
    // The cases for encryption and for decryption. Both hold a key, a block and the encrypted block.
    @Test
    fun theKnownAnswersOfNistMatch() {
        var count = 0
        for (file in listOf(aes256GfSbox, aes256KeySbox, aes256VarKey, aes256VarTxt)) {
            file.forEachCase { case ->
                val block = case.bytes("PLAINTEXT")
                assertEquals(case["CIPHERTEXT"], bytesToHex(encrypt(case.bytes("KEY"), block)))
                count++
            }
        }
        assertEquals(10 + 32 + 512 + 256, count)
    }

    // Appendix C.3 of FIPS 197
    @Test
    fun theExampleOfFips197Matches() {
        val key = ByteArray(32) { it.toByte() }
        assertEquals("8ea2b7ca516745bfeafc49904b496089", bytesToHex(encrypt(key, hex("00112233445566778899aabbccddeeff"))))
    }

    // The code encrypts several blocks at once. Here they differ, and each place gets each block.
    @Test
    fun blocksThatAreEncryptedTogetherDoNotMix() {
        val key = ByteArray(32) { (it * it).toByte() }
        val blocks = List(blocksPerState) { block -> ByteArray(16) { (37 * block + 11 * it).toByte() } }
        val expected = blocks.map { bytesToHex(encrypt(key, it)) }
        assertEquals(blocksPerState, expected.toSet().size)

        for (shift in blocks.indices) {
            val order = blocks.indices.map { (it + shift) % blocksPerState }
            val result = encryptTogether(key, order.map { blocks[it] })
            assertEquals(order.map { expected[it] }, result.map { bytesToHex(it) })
        }
    }

    /** The encrypted [block], from a state in which every block is this one. */
    private fun encrypt(key: ByteArray, block: ByteArray): ByteArray =
        encryptTogether(key, List(blocksPerState) { block }).distinctBy { bytesToHex(it) }.single()

    private fun encryptTogether(key: ByteArray, blocks: List<ByteArray>): List<ByteArray> {
        val words = IntArray(4 * blocksPerState) { blocks[it / 4].readIntLE(4 * (it % 4)) }
        Aes256(key).encrypt(words, Words(8))
        return List(blocksPerState) { block ->
            ByteArray(16).also { for (index in 0 until 4) it.writeIntLE(4 * index, words[4 * block + index]) }
        }
    }
}
