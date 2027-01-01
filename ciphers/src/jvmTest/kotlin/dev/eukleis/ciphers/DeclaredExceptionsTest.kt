package dev.eukleis.ciphers

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A class file names the exceptions of a function only when the function carries `@Throws`.
 * Kotlin/Native reads the same annotation: without it, the exception ends a Swift program.
 */
class DeclaredExceptionsTest {
    @Test
    fun theConstructorsDeclareTheirException() {
        val ciphers = listOf(XChaCha20Poly1305::class, ChaCha20Poly1305::class, Aes256Gcm::class)
        val constructors = ciphers.flatMap { it.java.constructors.toList() }

        // Aes256Gcm has two.
        assertEquals(4, constructors.size)
        for (constructor in constructors) {
            assertEquals(listOf<Class<*>>(IllegalArgumentException::class.java), constructor.exceptionTypes.toList(), "$constructor")
        }
    }

    // Each function has an overload without the associated data.
    @Test
    fun encryptAndDecryptDeclareTheirExceptions() {
        val exceptions = Aead::class.java.methods.groupBy({ it.name }, { it.exceptionTypes.toSet() })

        val ofEncrypt = setOf<Class<*>>(IllegalArgumentException::class.java, IllegalStateException::class.java)
        assertEquals(listOf(ofEncrypt, ofEncrypt), exceptions["encrypt"])
        val ofDecrypt = setOf<Class<*>>(InvalidCiphertextException::class.java)
        assertEquals(listOf(ofDecrypt, ofDecrypt), exceptions["decrypt"])
    }
}
