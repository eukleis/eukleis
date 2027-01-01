package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.withSecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals

/** `generate` with a scripted `SecureRandom`. A weaker source would also give keys that differ. */
class X25519SecureRandomTest {
    @Test
    fun `a new key is the bytes of the secure random source`() {
        // The function X25519 ignores some bits of the first and the last byte. They stay too.
        val draw = ByteArray(32) { (it * 7 + 0x27).toByte() }

        val privateKey = withSecureRandom(draw) { X25519.PrivateKey.generate() }
        assertEquals(bytesToHex(draw), bytesToHex(privateKey.toBytes()))
    }
}
