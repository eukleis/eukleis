package dev.eukleis.curves

import dev.eukleis.curves.edwards.TextbookEdwardsCurve
import dev.eukleis.curves.modular.DIGITS
import dev.eukleis.testkit.HeapDump
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What the computations with a private key leave on the heap: the numbers of the ladder, the points
 * for the public key, and the copies of bytes.
 */
class X25519ClearingTest {
    private val key = ByteArray(32) { 7 }
    private val otherKey = ByteArray(32) { 9 }
    private val peer = X25519.PrivateKey.fromBytes(ByteArray(32) { 5 }).publicKey

    /** [key] with the bits that RFC 7748 fixes. */
    private val clampedKey = listOf<Byte>(0) + List(30) { 7 } + 0x47

    // edwards25519 has the same p.
    private val p = TextbookEdwardsCurve.p

    @Test
    fun sharedSecretLeavesNothingElse() {
        val privateKey = X25519.PrivateKey.fromBytes(key)
        val otherPrivateKey = X25519.PrivateKey.fromBytes(otherKey)
        val heaps = heapsAfter { privateKey.sharedSecret(peer) }
        val numbers = heaps.numbersMod(p)
        val otherNumbers = heapsAfter { otherPrivateKey.sharedSecret(peer) }.numbersMod(p)

        assertEquals(emptySet(), numbers - otherNumbers, "the numbers that depend on the private key")
        // Without this line, the test would also pass when numbers had another size.
        assertTrue(numberOf(peer) in numbers, "the heap holds the number of the public key")
        assertNoScalarIn(heaps)
        val sharedSecret = privateKey.sharedSecret(peer).toList()
        for (heap in heaps) {
            assertEquals(1, heap.byteArrays(32).count { it == sharedSecret }, "arrays with the shared secret, one of them the result")
            assertFalse(sharedSecret.reversed() in heap.byteArrays(32), "the heap holds the shared secret in the other order")
        }
    }

    @Test
    fun publicKeyLeavesNothingElse() {
        val heaps = heapsAfter { X25519.PrivateKey.fromBytes(key).publicKey }
        val otherHeaps = heapsAfter { X25519.PrivateKey.fromBytes(otherKey).publicKey }

        val publicKey = numberOf(X25519.PrivateKey.fromBytes(key).publicKey)
        assertEquals(setOf(publicKey), heaps.numbersMod(p) - otherHeaps.numbersMod(p), "the numbers that depend on the private key")
        assertNoScalarIn(heaps)
        for (heap in heaps) assertEquals(listOf(List(DIGITS) { 0 }), heap.digits().distinct())
    }

    @Test
    fun fromBytesMakesNoCopyOfAnArrayWithAnotherSize() {
        val bytes = ByteArray(33) { if (it == 32) 0 else 7 }
        val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { X25519.PrivateKey.fromBytes(bytes) } }

        assertEquals(1, heap.byteArrays(33).count { it == bytes.toList() }, "arrays with the key, one of them the caller's")
    }

    private fun assertNoScalarIn(heaps: List<HeapDump>) {
        for (heap in heaps) {
            val arrays = heap.byteArrays(32)
            assertFalse(clampedKey in arrays, "the heap holds the scalar")
            assertFalse(clampedKey.reversed() in arrays, "the heap holds the scalar in the other order")
        }
    }

    private fun numberOf(publicKey: X25519.PublicKey) = BigInteger(1, publicKey.toBytes().reversedArray())
}
