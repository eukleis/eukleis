package dev.eukleis.curves

import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.limbsOf
import dev.eukleis.testkit.HeapDump
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the computations with a private key leave on the heap: the numbers of the ladder and the copies of bytes. */
class X25519ClearingTest {
    private val privateKey = X25519.PrivateKey.fromBytes(ByteArray(32) { 7 })
    private val otherPrivateKey = X25519.PrivateKey.fromBytes(ByteArray(32) { 9 })
    private val peer = X25519.PrivateKey.fromBytes(ByteArray(32) { 5 }).publicKey

    /** [privateKey] with the bits that RFC 7748 fixes. */
    private val clampedKey = listOf<Byte>(0) + List(30) { 7 } + 0x47

    @Test
    fun sharedSecretLeavesNothingElse() {
        val heap = HeapDump.after { privateKey.sharedSecret(peer) }
        val numbers = heap.intArrays(LIMBS).toSet()
        val otherNumbers = HeapDump.after { otherPrivateKey.sharedSecret(peer) }.intArrays(LIMBS).toSet()

        assertEquals(emptySet(), numbers - otherNumbers, "the numbers that depend on the private key")
        // Without this line, the test would also pass when numbers had another size.
        assertTrue(limbsOf(peer) in numbers, "the heap holds the number of the public key")
        assertFalse(clampedKey in heap.byteArrays(32), "the heap holds the scalar")
        val sharedSecret = privateKey.sharedSecret(peer).toList()
        assertEquals(1, heap.byteArrays(32).count { it == sharedSecret }, "arrays with the shared secret, one of them the result")
        assertFalse(sharedSecret.reversed() in heap.byteArrays(32), "the heap holds the shared secret in the other order")
    }

    @Test
    fun publicKeyLeavesNothingElse() {
        val heap = HeapDump.after { privateKey.publicKey }
        val numbers = heap.intArrays(LIMBS).toSet()
        val otherNumbers = HeapDump.after { otherPrivateKey.publicKey }.intArrays(LIMBS).toSet()

        assertEquals(setOf(limbsOf(privateKey.publicKey)), numbers - otherNumbers, "the numbers that depend on the private key")
        assertFalse(clampedKey in heap.byteArrays(32), "the heap holds the scalar")
    }

    @Test
    fun fromBytesMakesNoCopyOfAnArrayWithAnotherSize() {
        val bytes = ByteArray(33) { if (it == 32) 0 else 7 }
        val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { X25519.PrivateKey.fromBytes(bytes) } }

        assertEquals(1, heap.byteArrays(33).count { it == bytes.toList() }, "arrays with the key, one of them the caller's")
    }

    private fun limbsOf(publicKey: X25519.PublicKey): List<Int> = limbsOf(BigInteger(1, publicKey.toBytes().reversedArray()))
}
