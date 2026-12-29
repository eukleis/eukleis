package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger

// What a public key and a signature do in ECDSA. Neither of them is a secret, and a digest is none
// for a party that verifies.

/** Throws an [IllegalArgumentException] when [digest] does not have the size of a digest. */
internal fun requireDigest(digest: ByteArray) {
    require(digest.size == BYTES) { "a digest has $BYTES bytes, not ${digest.size}" }
}

/**
 * Whether the signature [compact] is one of [digest] by the private key of [publicKey], which is
 * in one of its two forms.
 *
 * It throws an [IllegalArgumentException] when [digest] does not have its size.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.verifyDigest(
    publicKey: ByteArray,
    digest: ByteArray,
    compact: ByteArray,
    requireLowS: Boolean,
): Boolean {
    requireDigest(digest)
    // Null only for a signature of another curve, which an unchecked cast lets through.
    val r = scalarFromBytes(compact, 0) ?: return false
    val s = scalarFromBytes(compact, BYTES) ?: return false
    if (requireLowS && isAboveHalf(s) == 1) return false

    // The signer's nonce times G is (digest/s)·G + (r/s)·publicKey.
    val inverse = newScalar()
    inverse.setToInverse(s)
    val ofBase = scalarFromBytesReduced(digest)
    ofBase.setToProduct(ofBase, inverse)
    val ofKey = newScalar()
    ofKey.setToProduct(r, inverse)
    val point = multiplyAndAddVariableTime(ofBase, ofKey, decodePoint(publicKey))
    // The identity gets the x-coordinate 0 here, and r is not 0.
    point.normalize()
    return scalarFromBytesReduced(point.x.toBytes()).isEqualTo(r) == 1
}

/**
 * The public key, in uncompressed form, for which the signature [compact] of [digest] is valid.
 * [recoveryId] is from 0 to 3. Bit 0 says that y of the signer's point is odd, and bit 1 that x of
 * the point is r + n and not r.
 *
 * It throws an [IllegalArgumentException] when [digest] does not have its size, or when there is no
 * such key.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.recoverPublicKey(
    compact: ByteArray,
    recoveryId: Int,
    digest: ByteArray,
): ByteArray {
    requireDigest(digest)
    val r = checkNotNull(scalarFromBytes(compact, 0))
    val s = checkNotNull(scalarFromBytes(compact, BYTES))

    // r is below n, and n is below p on both curves.
    val x = checkNotNull(fieldElementFromBytes(compact, 0))
    var hasX = true
    if (recoveryId >= 2) {
        x.setToSum(x, order)
        // When r + n is p or more, no x is that large, and the sum mod p is below r and so below n.
        hasX = scalarFromBytes(x.toBytes()) == null
    }
    val point = if (hasX) pointWithX(x, isOdd = recoveryId and 1) else null

    // s·point = digest·G + r·key, so the key is -(digest/r)·G + (s/r)·point.
    val key = point?.let {
        val inverse = newScalar()
        inverse.setToInverse(r)
        val ofBase = scalarFromBytesReduced(digest)
        ofBase.setToProduct(ofBase, inverse)
        ofBase.setToNegation(ofBase)
        val ofPoint = newScalar()
        ofPoint.setToProduct(s, inverse)
        multiplyAndAddVariableTime(ofBase, ofPoint, it)
    }
    require(key != null && key.normalize() == 1) { "no public key fits r, s and the recovery id of the signature" }
    return encodePoint(key)
}

/** Whether s of the signature [compact] is at most half of n. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.hasLowS(compact: ByteArray): Boolean =
    isAboveHalf(checkNotNull(scalarFromBytes(compact, BYTES))) == 0

/** Whether [scalar], from 0 to n-1, is above half of n: 1 or 0. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.isAboveHalf(scalar: S): Int {
    // Twice a number up to half of n stays below n, so it stays even. From twice a larger number,
    // the remainder mod n takes away n once, and n is odd.
    val double = newScalar()
    double.setToMultiple(scalar, 2)
    val isOdd = double.isOdd()
    double.clear()
    return isOdd
}
