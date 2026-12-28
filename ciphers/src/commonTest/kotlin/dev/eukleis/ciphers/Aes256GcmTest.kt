package dev.eukleis.ciphers

import kotlin.test.Test
import kotlin.test.assertFailsWith

// A dummy test. It calls the stub of Aes256Gcm.kt as a user of the library would, and expects the
// error of a stub. It fails when the constructor gets its code: replace it then with tests of the
// cipher.
class Aes256GcmTest {
    @Test
    fun constructorIsNotImplementedYet() {
        val key = ByteArray(Aes256Gcm.KEY_SIZE) { it.toByte() }

        assertFailsWith<NotImplementedError> { Aes256Gcm(key) }
    }
}
