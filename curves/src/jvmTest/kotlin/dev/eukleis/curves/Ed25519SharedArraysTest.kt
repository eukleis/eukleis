package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import dev.eukleis.testkit.whileAnotherThreadWrites
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// sign needs the message twice, for the nonce and for the challenge. verify needs R twice, for the
// challenge and for the equation, and PublicKey.fromBytes needs the bytes for the point and for the
// object. When another thread writes to the array between two reads, the two steps work with
// different bytes. The tests run on the JVM, where they can start a thread that shares the array.
class Ed25519SharedArraysTest {
    // If one nonce signed two messages, anyone could compute the private key from the signatures.
    @Test
    fun aMessageThatChangesDuringTheCallGetsItsOwnNonce() {
        val privateKey = Ed25519.PrivateKey.generate()
        val messages = listOf(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        // R depends on the nonce only.
        val signatures = messages.map { bytesToHex(privateKey.sign(it)) }.associateBy { it.take(64) }

        val seen = HashSet<String>()
        whileAnotherThreadWrites(messages) { shared ->
            var calls = 0
            while (calls < 5_000 || seen.size < 2 && calls < 50_000) {
                val signature = bytesToHex(privateKey.sign(shared))
                // A half-written message has another nonce, and is one of neither message.
                val expected = signatures[signature.take(64)]
                if (expected != null) {
                    assertEquals(expected, signature, "the signature with the same nonce, after $calls calls")
                    seen += signature
                }
                calls++
            }
        }
        assertEquals(signatures.values.toSet(), seen, "the signatures that came up")
    }

    // Neither of these signatures of "message" is valid. With R of the first one for the challenge and R
    // of the second one for the equation, verify would return true. Python's integers gave the numbers.
    @Test
    fun aSignatureThatChangesDuringTheCallIsNotValid() {
        val publicKey = Ed25519.PrivateKey.fromBytes(ByteArray(32) { 7 }).publicKey
        val message = "message".encodeToByteArray()
        val s = "c425b1b03d9b3f23d8af10da4e0b6818a356c24fd64ee065565253395a0f9001"
        val signatures = listOf(
            hex("1d7e7c72301c41761dacc045fae877b6539c6ae28f0056045f1516da147e3b70$s"),
            hex("0beb733c35ba2497e33d11c0757353b5d0555f7e59c9af3c5eb004466fb89ba4$s"),
        )
        for (signature in signatures) assertEquals(false, publicKey.verify(signature, message))

        whileAnotherThreadWrites(signatures) { shared ->
            repeat(10_000) { assertEquals(false, publicKey.verify(shared, message), "after $it calls") }
        }
    }

    // The two arrays differ in one byte, so that no third one comes up.
    @Test
    fun aPublicKeyThatChangesDuringTheCallIsAPoint() {
        val point = hex("03" + "00".repeat(31))
        val noPoint = hex("02" + "00".repeat(31))
        var accepted = 0
        var refused = 0
        whileAnotherThreadWrites(listOf(point, noPoint)) { shared ->
            repeat(20_000) {
                val publicKey = try {
                    Ed25519.PublicKey.fromBytes(shared)
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (publicKey == null) {
                    refused++
                } else {
                    accepted++
                    assertEquals(bytesToHex(point), bytesToHex(publicKey.toBytes()), "after $it calls")
                }
            }
        }
        assertTrue(accepted > 0 && refused > 0, "$accepted keys were accepted and $refused refused")
    }
}
