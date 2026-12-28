package dev.eukleis.ciphers

import kotlin.test.Test
import kotlin.test.assertFailsWith

// A dummy test. It calls the stub of ChaCha20Poly1305.kt as a user of the library would, and
// expects the error of a stub. It fails when the constructor gets its code: replace it then with
// tests of the cipher.
class ChaCha20Poly1305Test {
    @Test
    fun constructorIsNotImplementedYet() {
        val key = ByteArray(ChaCha20Poly1305.KEY_SIZE) { it.toByte() }

        assertFailsWith<NotImplementedError> { ChaCha20Poly1305(key) }
    }
}
