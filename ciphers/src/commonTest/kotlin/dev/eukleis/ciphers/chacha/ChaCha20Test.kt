package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.draftHChaCha20
import dev.eukleis.ciphers.draftXChaCha20
import dev.eukleis.ciphers.rfc8439ChaCha20
import dev.eukleis.ciphers.rfc8439ChaCha20Block
import dev.eukleis.ciphers.rfc8439Poly1305Key
import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals

class ChaCha20Test {
    @Test
    fun theKeyStreamOfOneBlockMatches() {
        rfc8439ChaCha20Block.forEachCase { case ->
            // Zeros XOR the key stream are the key stream.
            val block = ByteArray(64)
            ChaCha20(case.bytes("Key"), case.bytes("Nonce"), case.int("Counter")).xor(block)
            assertEquals(case["Keystream"], bytesToHex(block))
        }
    }

    // Of 64, 114, 127 and 375 bytes
    @Test
    fun encryptedMessagesMatch() {
        rfc8439ChaCha20.forEachCase { case ->
            val text = case.bytes("Plaintext")
            ChaCha20(case.bytes("Key"), case.bytes("Nonce"), case.int("Counter")).xor(text)
            assertEquals(case["Ciphertext"], bytesToHex(text))
        }
    }

    // The first 32 bytes of block 0
    @Test
    fun theKeysOfPoly1305Match() {
        rfc8439Poly1305Key.forEachCase { case ->
            val block = ByteArray(64)
            ChaCha20(case.bytes("Key"), case.bytes("Nonce"), counter = 0).xor(block)
            assertEquals(case["OneTimeKey"], bytesToHex(block.copyOf(32)))
        }
    }

    // The ciphers take the key of Poly1305 from block 0, and encrypt the message from block 1 on.
    @Test
    fun eachCallStartsAtTheNextBlock() {
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(12) { (it + 50).toByte() }
        val expected = ByteArray(192).also { ChaCha20(key, nonce, counter = 0).xor(it) }

        val stream = ChaCha20(key, nonce, counter = 0)
        val first = ByteArray(64).also { stream.xor(it) }
        val second = ByteArray(5).also { stream.xor(it) }
        val third = ByteArray(64).also { stream.xor(it) }
        assertEquals(bytesToHex(expected.copyOfRange(0, 64)), bytesToHex(first))
        assertEquals(bytesToHex(expected.copyOfRange(64, 69)), bytesToHex(second))
        assertEquals(bytesToHex(expected.copyOfRange(128, 192)), bytesToHex(third))
    }

    // The code makes two blocks at a time, and a last one alone when their number is odd.
    @Test
    fun aLongMessageGetsOneBlockAfterTheOther() {
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(12) { (it + 50).toByte() }
        fun block(counter: Int) = bytesToHex(ByteArray(64).also { ChaCha20(key, nonce, counter).xor(it) })

        for (count in 1..5) {
            val stream = ChaCha20(key, nonce, counter = 7)
            val message = ByteArray(64 * count).also { stream.xor(it) }
            assertEquals((7 until 7 + count).joinToString("") { block(it) }, bytesToHex(message), "$count blocks")

            val next = ByteArray(64).also { stream.xor(it) }
            assertEquals(block(7 + count), bytesToHex(next), "the block after $count blocks")
        }
    }

    // The tag follows the encrypted bytes in the same array.
    @Test
    fun bytesFromTheEndIndexOnStayAsTheyAre() {
        for (end in listOf(0, 1, 63, 64, 65, 127, 128, 130)) {
            val data = ByteArray(150)
            ChaCha20(ByteArray(32), ByteArray(12), counter = 0).xor(data, end)

            val expected = ByteArray(end).also { ChaCha20(ByteArray(32), ByteArray(12), counter = 0).xor(it) }
            assertEquals(bytesToHex(expected + ByteArray(150 - end)), bytesToHex(data), "$end bytes")
        }
    }

    @Test
    fun theSubkeyOfHChaCha20Matches() {
        draftHChaCha20.forEachCase { case ->
            assertEquals(case["Subkey"], bytesToHex(hChaCha20(case.bytes("Key"), case.bytes("Nonce"))))
        }
    }

    @Test
    fun messagesEncryptedWithALongNonceMatch() {
        draftXChaCha20.forEachCase { case ->
            val text = case.bytes("Plaintext")
            xChaCha20(case.bytes("Key"), case.bytes("Nonce"), case.int("Counter")).xor(text)
            assertEquals(case["Ciphertext"], bytesToHex(text))
        }
    }
}
