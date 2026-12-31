package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.HeapDump
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.weierstrass.DIGITS
import dev.eukleis.curves.weierstrass.publicKeyOf
import dev.eukleis.hashes.sha256
import kotlin.experimental.xor
import kotlin.test.Test
import kotlin.test.assertEquals

class SchnorrClearingTest {
    @Test
    fun signSchnorrLeavesNoSecret() {
        // y of the public key is odd, so the signature comes from the negative of the key. The test can
        // look for its bytes. It holds those of the key itself.
        val privateKey = ByteArray(32) { 5 }
        val publicKey = Curve.publicKeyOf(privateKey)
        assertEquals(1, publicKey.last().toInt() and 1, "y is odd")
        val message = ByteArray(5) { 1 }
        val auxRand = ByteArray(32) { 3 }
        val signature = signSchnorr(privateKey, publicKey, message, auxRand)

        val heap = HeapDump.after { signSchnorr(privateKey, publicKey, message, auxRand) }

        // The steps of BIP-340, which has other names for some of the numbers.
        val x = publicKey.copyOfRange(1, 33)
        val key = checkNotNull(Scalar.fromBytes(privateKey))
        val negativeOfKey = negativeOf(key)
        val hashOfAuxRand = taggedHash("BIP0340/aux", auxRand)
        val maskedKey = negativeOfKey.toBytes()
        for (index in maskedKey.indices) maskedKey[index] = maskedKey[index] xor hashOfAuxRand[index]
        val nonceBytes = taggedHash("BIP0340/nonce", maskedKey + x + message)
        val nonce = Scalar.fromBytesReduced(nonceBytes)
        val negativeOfNonce = negativeOf(nonce)
        assertEquals(signature.take(32), Curve.publicKeyOf(nonceBytes).slice(1..32), "r of the nonce that the test looks for")
        // Anyone can compute the challenge, and with it the key from this product.
        val challenge = Scalar.fromBytesReduced(taggedHash("BIP0340/challenge", signature.copyOf(32) + x + message))
        val challengeTimesKey = Scalar().also { it.setToProduct(challenge, negativeOfKey) }

        val secretBytes = mapOf(
            "the negative of the key" to negativeOfKey.toBytes(),
            "the masked key" to maskedKey,
            "the nonce" to nonceBytes,
            "the negative of the nonce" to negativeOfNonce.toBytes(),
        )
        val secretNumbers = mapOf(
            "the key" to key,
            "the negative of the key" to negativeOfKey,
            "the nonce" to nonce,
            "the negative of the nonce" to negativeOfNonce,
            "the product of the challenge and the key" to challengeTimesKey,
        )
        val byteArrays = heap.byteArrays(32).toSet()
        val limbs = heap.intArrays(LIMBS).toSet()
        assertEquals(emptySet(), secretBytes.filterValues { it.toList() in byteArrays }.keys, "byte arrays on the heap")
        assertEquals(emptySet(), secretNumbers.filterValues { it.limbs.toList() in limbs }.keys, "numbers on the heap")
        assertEquals(listOf(List(DIGITS) { 0 }), heap.digits().distinct())
    }

    private fun negativeOf(scalar: Scalar) = Scalar().also { it.setToNegation(scalar) }

    private fun taggedHash(tag: String, message: ByteArray): ByteArray {
        val digest = sha256(tag.encodeToByteArray())
        return sha256(digest + digest + message)
    }
}
