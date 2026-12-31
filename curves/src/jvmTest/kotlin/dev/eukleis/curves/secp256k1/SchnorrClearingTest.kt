package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.digits
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.weierstrass.DIGITS
import dev.eukleis.curves.weierstrass.publicKeyOf
import dev.eukleis.hashes.sha256
import dev.eukleis.testkit.HeapDump
import kotlin.experimental.xor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SchnorrClearingTest {
    private val privateKey = ByteArray(32) { 5 }
    private val message = ByteArray(5) { 1 }
    private val auxRand = ByteArray(32) { 3 }

    @Test
    fun signSchnorrLeavesNoSecret() {
        val publicKey = Curve.publicKeyOf(privateKey)
        val signature = signSchnorr(privateKey, publicKey, message, auxRand)

        val heap = HeapDump.after { signSchnorr(privateKey, publicKey, message, auxRand) }

        val steps = Steps(publicKey)
        assertEquals(signature.toList(), steps.signature.toList(), "the signature of the steps that the test looks for")
        assertNoSecretOf(steps, heap)
    }

    // A wrong public key stands for an error in the computation, as in SchnorrTest.
    @Test
    fun signSchnorrLeavesNoPartOfASignatureThatIsNotValid() {
        val wrongPublicKey = Curve.publicKeyOf(ByteArray(32) { 6 })

        val heap = HeapDump.after {
            assertFailsWith<IllegalStateException> { signSchnorr(privateKey, wrongPublicKey, message, auxRand) }
        }

        val steps = Steps(wrongPublicKey)
        assertNoSecretOf(steps, heap)
        assertFalse(steps.signature.toList() in heap.byteArrays(64), "the heap holds the signature")
        assertFalse(steps.s.toBytes().toList() in heap.byteArrays(32), "the heap holds the bytes of s")
        // The check reads s from the bytes again, and the limbs can differ then.
        val limbsOfS = listOf(steps.s, Scalar.fromBytesReduced(steps.s.toBytes())).map { it.limbs.toList() }
        assertEquals(emptySet(), heap.intArrays(LIMBS).toSet() intersect limbsOfS.toSet(), "s on the heap")
    }

    private fun assertNoSecretOf(steps: Steps, heap: HeapDump) {
        val secretBytes = mapOf(
            "the negative of the key" to steps.negativeOfKey.toBytes(),
            "the masked key" to steps.maskedKey,
            "the nonce" to steps.nonceBytes,
            "the negative of the nonce" to steps.negativeOfNonce.toBytes(),
        )
        val secretNumbers = mapOf(
            "the key" to steps.key,
            "the negative of the key" to steps.negativeOfKey,
            "the nonce" to steps.nonce,
            "the negative of the nonce" to steps.negativeOfNonce,
            "the product of the challenge and the key" to steps.challengeTimesKey,
        )
        val byteArrays = heap.byteArrays(32).toSet()
        val limbs = heap.intArrays(LIMBS).toSet()
        assertEquals(emptySet(), secretBytes.filterValues { it.toList() in byteArrays }.keys, "byte arrays on the heap")
        assertEquals(emptySet(), secretNumbers.filterValues { it.limbs.toList() in limbs }.keys, "numbers on the heap")
        assertEquals(listOf(List(DIGITS) { 0 }), heap.digits().distinct())
    }

    /** The steps of BIP-340, which has other names for some of the numbers. */
    private inner class Steps(publicKey: ByteArray) {
        private val x = publicKey.copyOfRange(1, 33)
        val key = checkNotNull(Scalar.fromBytes(privateKey))

        // y of the public key is odd, so the signature comes from the negative of the key. A test can
        // look for its bytes. It holds those of the key itself.
        val negativeOfKey = negativeOf(key)
        val maskedKey = negativeOfKey.toBytes().also {
            val hashOfAuxRand = taggedHash("BIP0340/aux", auxRand)
            for (index in it.indices) it[index] = it[index] xor hashOfAuxRand[index]
        }
        val nonceBytes = taggedHash("BIP0340/nonce", maskedKey + x + message)
        val nonce = Scalar.fromBytesReduced(nonceBytes)
        val negativeOfNonce = negativeOf(nonce)
        private val pointOfNonce = Curve.publicKeyOf(nonceBytes)
        private val r = pointOfNonce.copyOfRange(1, 33)

        // Anyone can compute the challenge, and with it the key from this product.
        private val challenge = Scalar.fromBytesReduced(taggedHash("BIP0340/challenge", r + x + message))
        val challengeTimesKey = Scalar().also { it.setToProduct(challenge, negativeOfKey) }
        val s = Scalar().also { it.setToSum(challengeTimesKey, if (isOdd(pointOfNonce)) negativeOfNonce else nonce) }
        val signature = r + s.toBytes()

        init {
            check(isOdd(publicKey)) { "y of the public key is even" }
        }
    }

    /** Whether y of the uncompressed [point] is odd. */
    private fun isOdd(point: ByteArray) = point.last().toInt() and 1 == 1

    private fun negativeOf(scalar: Scalar) = Scalar().also { it.setToNegation(scalar) }

    private fun taggedHash(tag: String, message: ByteArray): ByteArray {
        val digest = sha256(tag.encodeToByteArray())
        return sha256(digest + digest + message)
    }
}
