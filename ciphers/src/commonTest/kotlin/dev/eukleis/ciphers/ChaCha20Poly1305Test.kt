package dev.eukleis.ciphers

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.VectorFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ChaCha20Poly1305Test {
    @Test
    fun theMessagesOfRfc8439Match() {
        rfc8439ChaCha20Poly1305.forEachCase { case -> assertMatches(case, ChaCha20Poly1305(case.bytes("Key"))) }
    }

    @Test
    fun theMessagesOfWycheproofGetTheirResults() {
        assertWycheproof(chaCha20Poly1305Wycheproof, ChaCha20Poly1305.NONCE_SIZE, valid = 256, ::ChaCha20Poly1305)
    }
}

/** Encrypts and decrypts a [case] of an RFC. */
internal fun assertMatches(case: VectorCase, cipher: Aead) {
    val ciphertext = case["Ciphertext"] + case["Tag"]
    val encrypted = cipher.encrypt(case.bytes("Plaintext"), case.bytes("Nonce"), case.bytes("AAD"))
    assertEquals(ciphertext, bytesToHex(encrypted))
    assertEquals(case["Plaintext"], bytesToHex(cipher.decrypt(encrypted, case.bytes("Nonce"), case.bytes("AAD"))))
}

/**
 * Encrypts and decrypts each valid case of [file], and expects that [Aead.decrypt] refuses the
 * others. A case with a nonce of another size is not valid here, whatever the file says.
 */
internal fun assertWycheproof(file: VectorFile, nonceSize: Int, valid: Int, cipherOf: (key: ByteArray) -> Aead) {
    var count = 0
    file.forEachCase { case ->
        val cipher = cipherOf(case.bytes("key"))
        val nonce = case.bytes("iv")
        val associatedData = case.bytes("aad")
        val ciphertext = case.bytes("ct") + case.bytes("tag")
        if (case["result"] == "valid" && nonce.size == nonceSize) {
            val encrypted = cipher.encrypt(case.bytes("msg"), nonce, associatedData)
            assertEquals(bytesToHex(ciphertext), bytesToHex(encrypted), case["comment"])
            assertEquals(case["msg"], bytesToHex(cipher.decrypt(ciphertext, nonce, associatedData)), case["comment"])
            count++
        } else {
            assertFailsWith<InvalidCiphertextException>(case["comment"]) { cipher.decrypt(ciphertext, nonce, associatedData) }
            if (nonce.size != nonceSize) {
                assertFailsWith<IllegalArgumentException>(case["comment"]) { cipher.encrypt(case.bytes("msg"), nonce, associatedData) }
            }
        }
    }
    assertEquals(valid, count, "valid cases")
}
