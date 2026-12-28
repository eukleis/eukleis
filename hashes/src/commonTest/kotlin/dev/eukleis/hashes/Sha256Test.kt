package dev.eukleis.hashes

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of Sha256.kt as a user of the library would, and expects
// the error of a stub. A test fails once its function has its code and everything that the test
// calls before it has its code too: replace the test then with tests of what the function does.
class Sha256Test {
    private val message = "abc".encodeToByteArray()

    @Test
    fun sha256IsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { sha256(message) }
    }

    @Test
    fun constructorIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Sha256() }
    }

    @Test
    fun updateIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Sha256().update(message) }
    }

    @Test
    fun digestIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Sha256().update(message).digest() }
    }

    @Test
    fun copyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Sha256().update(message).copy() }
    }
}
