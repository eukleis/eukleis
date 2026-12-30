package dev.eukleis.ciphers

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Aes256GcmTest : Aes256GcmVectorsTest(::Aes256Gcm)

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
        assertEquals(375, count)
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
        assertEquals(184 to 191, valid to invalid)
    }

    @Test
    fun theMessagesOfWycheproofGetTheirResults() {
        assertWycheproof(aes256GcmWycheproof, Aes256Gcm.NONCE_SIZE, valid = 39, cipherOf)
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
