package dev.eukleis.hashes

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of HmacSha256.kt as a user of the library would, and
// expects the error of a stub. A test fails once its function has its code and everything that
// the test calls before it has its code too: replace the test then with tests of what the
// function does.
class HmacSha256Test {
    private val key = ByteArray(32) { it.toByte() }
    private val message = "abc".encodeToByteArray()

    @Test
    fun hmacSha256IsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { hmacSha256(key, message) }
    }

    @Test
    fun constructorIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { HmacSha256(key) }
    }

    @Test
    fun updateIsNotImplementedYet() {
        // The second and the third byte of the message.
        assertFailsWith<NotImplementedError> { HmacSha256(key).update(message, startIndex = 1, endIndex = 3) }
    }

    @Test
    fun digestIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { HmacSha256(key).update(message).digest() }
    }

    @Test
    fun copyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { HmacSha256(key).update(message).copy() }
    }
}
