package dev.eukleis.ciphers

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of Aead.kt as a user of the library would, and expects the
// error of a stub.
//
// Aead has no public constructor, so the tests reach its functions through XChaCha20Poly1305,
// whose constructor is a stub too. A test fails once its function and that constructor have
// their code: replace the test then with tests of what the function does.
class AeadTest {
    private val key = ByteArray(XChaCha20Poly1305.KEY_SIZE) { it.toByte() }
    private val nonce = ByteArray(XChaCha20Poly1305.NONCE_SIZE) { 0x24 }
    private val plaintext = "attack at dawn".encodeToByteArray()
    private val associatedData = "message 7".encodeToByteArray()

    @Test
    fun encryptIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            // Code that names only the class Aead works with each of the three ciphers.
            val cipher: Aead = XChaCha20Poly1305(key)
            cipher.encrypt(plaintext, associatedData)
        }
    }

    @Test
    fun decryptIsNotImplementedYet() {
        // As long as a result of encrypt for an empty plaintext: a nonce and a tag.
        val ciphertext = ByteArray(XChaCha20Poly1305.NONCE_SIZE + XChaCha20Poly1305.TAG_SIZE)

        assertFailsWith<NotImplementedError> { XChaCha20Poly1305(key).decrypt(ciphertext) }
    }

    @OptIn(ExplicitNonce::class)
    @Test
    fun encryptWithNonceIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            XChaCha20Poly1305(key).encryptWithNonce(nonce, plaintext, associatedData)
        }
    }

    @Test
    fun decryptWithNonceIsNotImplementedYet() {
        // As long as a result of encryptWithNonce for an empty plaintext: a tag.
        val ciphertext = ByteArray(XChaCha20Poly1305.TAG_SIZE)

        assertFailsWith<NotImplementedError> { XChaCha20Poly1305(key).decryptWithNonce(nonce, ciphertext) }
    }
}
