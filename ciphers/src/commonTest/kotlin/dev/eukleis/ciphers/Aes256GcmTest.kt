package dev.eukleis.ciphers

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Aes256GcmTest : Aes256GcmVectorsTest({ key -> Aes256Gcm(key, 12..Int.MAX_VALUE) }) {
    @Test
    @Suppress("InvalidRange")
    fun aRangeWithAShorterNonceOrWithoutAnyIsRefused() {
        val messages = mapOf(
            11..16 to "a nonce has at least 12 bytes, not 11",
            0..12 to "a nonce has at least 12 bytes, not 0",
            16..12 to "the range 16..12 has no size for a nonce",
        )
        for ((nonceSizes, message) in messages) {
            val failure = assertFailsWith<IllegalArgumentException>(message) { Aes256Gcm(ByteArray(32), nonceSizes) }
            assertEquals(message, failure.message)
        }
    }
}

/** The published messages. [Aes256Gcm] uses the instructions of the processor where it can, so the Kotlin code has a test class too. */
abstract class Aes256GcmVectorsTest(private val cipherOf: (key: ByteArray) -> Aead) {
    @Test
    fun theMessagesOfNistMatch() {
        var count = 0
        aes256GcmEncrypt.forEachCase { case ->
            val encrypted = cipherOf(case.bytes("Key")).encrypt(case.bytes("PT"), case.bytes("IV"), case.bytes("AAD"))
            assertEquals(case["CT"] + case["Tag"], bytesToHex(encrypted))
            count++
        }
        // Half of them have a nonce of 12 bytes, and the others one of 128 bytes.
        assertEquals(750, count)
    }

    // A line FAIL in place of the plaintext marks the messages that are not valid.
    @Test
    fun theCiphertextsOfNistGetTheirResults() {
        var valid = 0
        var invalid = 0
        aes256GcmDecrypt.forEachCase { case ->
            val cipher = cipherOf(case.bytes("Key"))
            val ciphertext = case.bytes("CT") + case.bytes("Tag")
            if ("FAIL" in case) {
                assertFailsWith<InvalidCiphertextException> { cipher.decrypt(ciphertext, case.bytes("IV"), case.bytes("AAD")) }
                invalid++
            } else {
                assertEquals(case["PT"], bytesToHex(cipher.decrypt(ciphertext, case.bytes("IV"), case.bytes("AAD"))))
                valid++
            }
        }
        assertEquals(372 to 378, valid to invalid)
    }

    // 39 of the valid messages have a nonce of 12 bytes, 19 one of 16 bytes, and 6 one of 15, 20, 32,
    // 64, 128 or 257 bytes. Twelve of the 19 start the counter at a chosen number, such as 2^32 - 1,
    // after which it goes on at 0.
    @Test
    fun theMessagesOfWycheproofGetTheirResults() {
        assertWycheproof(aes256GcmWycheproof, 12..Int.MAX_VALUE, valid = 64, cipherOf)
    }

    // The messages of Wycheproof with a nonce of 16 bytes have at most 40 bytes and no associated
    // data. OpenSSL 4.0.2 made the end of the encrypted text and the tag.
    @Test
    fun aLongMessageWithANonceOf16BytesMatches() {
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(16) { (32 + it).toByte() }
        val message = ByteArray(1000) { (3 * it).toByte() }
        val ciphertext = cipherOf(key).encrypt(message, nonce, associatedData = ByteArray(20) { it.toByte() })
        val end = ciphertext.copyOfRange(message.size - 20, ciphertext.size)
        assertEquals("f596a68eb176b9c635eb133a9e7657a1dedaccf3" + "895bf3f4caf5c3d2fca7d7f353e1c926", bytesToHex(end))
    }

    // The messages in the files above have at most 33 blocks. This one has 65,543, so the counter
    // needs three of its four bytes. OpenSSL 3.5.9 made the end of the encrypted text and the tag.
    @Test
    fun aMessageOfOneMebibyteMatches() {
        val message = ByteArray((1 shl 20) + 100)
        val ciphertext = cipherOf(ByteArray(32) { it.toByte() }).encrypt(message, nonce = ByteArray(12))
        val end = ciphertext.copyOfRange(message.size - 20, ciphertext.size)
        assertEquals("e358c78feddc5aeab1466efb3438696450d72ab3" + "bfa11e35a5710de1d10c55a9f0967a5d", bytesToHex(end))
    }
}
