package dev.eukleis.hashes

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of HkdfSha256.kt as a user of the library would, and
// expects the error of a stub. The test of a function fails when the function gets its code:
// replace it then with tests of what the function does.
class HkdfSha256Test {
    private val ikm = ByteArray(32) { it.toByte() }
    private val salt = ByteArray(16) { 0x5a }
    private val info = "eukleis test".encodeToByteArray()

    @Test
    fun hkdfSha256IsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { hkdfSha256(ikm, salt, info, length = 42) }
    }

    @Test
    fun hkdfSha256ExtractIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { hkdfSha256Extract(ikm, salt = null) }
    }

    @Test
    fun hkdfSha256ExpandIsNotImplementedYet() {
        // 32 bytes, as the pseudorandom key that hkdfSha256Extract returns.
        val prk = ByteArray(32) { 0x33 }

        assertFailsWith<NotImplementedError> { hkdfSha256Expand(prk, info, length = 42) }
    }
}
