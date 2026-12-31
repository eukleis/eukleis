package dev.eukleis.curves

import dev.eukleis.curves.weierstrass.DIGITS
import dev.eukleis.curves.weierstrass.DeterministicNonces
import dev.eukleis.testkit.HeapDump
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

// The local arrays of signing and of ECDH. The tests in the folder weierstrass cover the numbers.
class WeierstrassPrivateKeyClearingTest {
    private val clearDigits = List(DIGITS) { 0 }

    @Test
    fun fromBytesMakesNoCopyOfAnArrayWithAnotherSize() {
        // A key with a 0 before it, as a library with signed numbers writes it.
        val bytes = ByteArray(33) { if (it == 0) 0 else 7 }
        for (curve in listOf(secp256k1Keys, p256Keys)) {
            val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { curve.privateKeyFromBytes(bytes) } }

            assertEquals(1, heap.byteArrays(33).count { it == bytes.toList() }, "arrays with the key, one of them the caller's")
        }
    }

    @Test
    fun signDigestLeavesNoNonceOnSecp256k1() = signDigestLeavesNoNonce(secp256k1Keys)

    @Test
    fun signDigestLeavesNoNonceOnP256() = signDigestLeavesNoNonce(p256Keys)

    private fun <K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> signDigestLeavesNoNonce(curve: CurveKeys<K, S>) {
        val privateKey = curve.privateKeyFromBytes(ByteArray(32) { 7 })
        val digest = ByteArray(32) { 1 }
        val signature = privateKey.signDigest(digest).toCompact()

        val heap = HeapDump.after { privateKey.signDigest(digest) }

        val nonce = DeterministicNonces(privateKey.toBytes(), digest, extraEntropy = null).next()
        // r is x of the point that belongs to the nonce.
        val pointOfNonce = curve.privateKeyFromBytes(nonce).publicKey.toBytes()
        assertEquals(signature.take(32), pointOfNonce.drop(1), "r of the nonce that the test looks for")
        assertFalse(nonce.toList() in heap.byteArrays(32), "the heap holds the nonce")
        assertEquals(listOf(clearDigits), heap.digits().distinct())
    }

    @Test
    fun sharedSecretLeavesNoDigitsOfTheKey() {
        for (curve in listOf(secp256k1Keys, p256Keys)) sharedSecretLeavesNoDigitsOfTheKey(curve)
    }

    private fun <K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> sharedSecretLeavesNoDigitsOfTheKey(curve: CurveKeys<K, S>) {
        val privateKey = curve.privateKeyFromBytes(ByteArray(32) { 7 })
        val peer = curve.privateKeyFromBytes(ByteArray(32) { 5 }).publicKey

        val heap = HeapDump.after { privateKey.sharedSecret(peer) }

        assertEquals(listOf(clearDigits), heap.digits().distinct())
    }
}
