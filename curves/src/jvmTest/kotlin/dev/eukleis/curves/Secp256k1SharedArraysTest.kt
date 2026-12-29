package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

// signSchnorr needs the message twice, for the nonce and for the challenge, and verify needs r
// twice, for the challenge and for the comparison. When another thread writes to the array between
// two reads, the two steps work with different bytes. The tests run on the JVM, where they can
// start a thread that shares the array.
class Secp256k1SharedArraysTest {
    // If one nonce signed two messages, anyone could compute the private key from the signatures.
    @Test
    fun aMessageThatChangesDuringTheCallGetsItsOwnNonce() {
        val privateKey = Secp256k1.PrivateKey.generate()
        // With new random bytes, no two signatures would have the same nonce anyway.
        val auxRand = ByteArray(32)
        val messages = listOf(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        // r depends on the nonce only.
        val signatures = messages.map { bytesToHex(privateKey.signSchnorr(it, auxRand)) }.associateBy { it.take(64) }

        val seen = HashSet<String>()
        whileAnotherThreadWrites(messages) { shared ->
            var calls = 0
            while (calls < 2000 || seen.size < 2 && calls < 20_000) {
                val signature = bytesToHex(privateKey.signSchnorr(shared, auxRand))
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

    // Neither of these signatures of "abc" is valid. r of the second one is x of the point that
    // verify computes for the first one, so the two pass together: the first one for the challenge
    // and the second one for the comparison. Python's integers gave the numbers.
    @Test
    fun aSignatureThatChangesDuringTheCallIsNotValid() {
        val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes)
        val s = "f8a885186c5744bca92e6b951cce9c7771992790f25bc8cf6c7ec515fcb4d02c"
        val signatures = listOf(
            hex("ef958f0fb3d2d4d11ca53fea25cc7ba903f848827b8426394f554a17b3b84cfd$s"),
            hex("15b57d963d80977dba2a59b436735536324ff4ff88f8a5cc8883e9ac7e675950$s"),
        )
        for (signature in signatures) assertEquals(false, publicKey.verify(signature, message))

        whileAnotherThreadWrites(signatures) { shared ->
            repeat(5000) { assertEquals(false, publicKey.verify(shared, message), "after $it calls") }
        }
    }

    /** Calls [test] with an array to which another thread writes the [values] again and again. */
    private fun whileAnotherThreadWrites(values: List<ByteArray>, test: (shared: ByteArray) -> Unit) {
        val shared = values[0].copyOf()
        val isDone = AtomicBoolean(false)
        val writer = thread(isDaemon = true) {
            while (!isDone.get()) for (value in values) value.copyInto(shared)
        }
        try {
            test(shared)
        } finally {
            isDone.set(true)
            writer.join()
        }
    }
}
