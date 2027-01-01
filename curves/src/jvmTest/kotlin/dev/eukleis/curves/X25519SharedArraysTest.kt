package dev.eukleis.curves

import dev.eukleis.testkit.whileAnotherThreadWrites
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

// PublicKey.fromBytes needs the bytes twice, for the check and for the object. When another thread
// writes to the array between two reads, the object could hold bytes that nobody checked. The test
// runs on the JVM, where it can start a thread that shares the array.
class X25519SharedArraysTest {
    // With a key of low order, the shared secret would be 0, and the KDoc of sharedSecret tells
    // callers that they do not need to check for that.
    @Test
    fun aPublicKeyThatChangesDuringTheCallIsNotOneOfLowOrder() {
        val basePoint = ByteArray(32).also { it[0] = 9 }
        val lowOrder = ByteArray(32)
        var accepted = 0
        var refused = 0
        whileAnotherThreadWrites(listOf(basePoint, lowOrder)) { shared ->
            repeat(50_000) {
                val publicKey = try {
                    X25519.PublicKey.fromBytes(shared)
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (publicKey == null) {
                    refused++
                } else {
                    accepted++
                    assertContentEquals(basePoint, publicKey.toBytes(), "after $it calls")
                }
            }
        }
        assertTrue(accepted > 0 && refused > 0, "$accepted keys were accepted and $refused refused")
    }
}
