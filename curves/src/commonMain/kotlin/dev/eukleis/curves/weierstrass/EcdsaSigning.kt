package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger

/** An ECDSA signature: r and s in [compact] form, and the recovery id. */
internal class RecoverableSignature(val compact: ByteArray, val recoveryId: Int)

/**
 * Signs [digest] with [privateKey], a number from 1 to n-1, and with the nonces of RFC 6979. s
 * follows the rule of the curve.
 *
 * It throws an [IllegalArgumentException] when [digest] or [extraEntropy] does not have its size.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.signDigest(
    privateKey: ByteArray,
    digest: ByteArray,
    extraEntropy: ByteArray?,
): RecoverableSignature {
    requireDigest(digest)
    require(extraEntropy == null || extraEntropy.size == BYTES) {
        "the extra entropy has $BYTES bytes, not ${extraEntropy?.size}"
    }
    // The only read of the caller's array, which another thread can change during the call. If the
    // nonce came from one read and s from another, one nonce could sign two digests, and two such
    // signatures give the private key away.
    val reduced = scalarFromBytesReduced(digest).toBytes()
    val nonces = DeterministicNonces(privateKey, reduced, extraEntropy)
    val signature = signDigest(privateKey, reduced, nonces::next)
    nonces.clear()
    return signature
}

/** Does the same with the first nonce from [nextNonce] that gives a signature, and overwrites each nonce. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.signDigest(
    privateKey: ByteArray,
    digest: ByteArray,
    nextNonce: () -> ByteArray,
): RecoverableSignature {
    while (true) {
        val nonce = nextNonce()
        val signature = signWithNonce(privateKey, digest, nonce)
        nonce.fill(0)
        if (signature != null) return signature
    }
}

/**
 * The signature with one nonce, or null when [nonce] is 0, or n or more, or when it makes r or s 0.
 *
 * The branches here tell only that a nonce was refused. Such a nonce is never used.
 */
private fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.signWithNonce(
    privateKey: ByteArray,
    digest: ByteArray,
    nonce: ByteArray,
): RecoverableSignature? {
    val k = scalarFromBytes(nonce) ?: return null
    // Anyone can compute this point from the signature and the public key, except for its z.
    val point = multiplyBase(k)
    point.normalize()
    val x = point.x.toBytes()
    // The nonce 0 gives the identity, whose x is 0 here. So r is 0 then.
    val r = scalarFromBytesReduced(x)

    // s = (digest + r·privateKey)/k
    val s = checkNotNull(scalarFromBytes(privateKey))
    s.setToProduct(s, r)
    s.setToSum(s, scalarFromBytesReduced(digest))
    k.setToInverse(k)
    s.setToProduct(s, k)
    k.clear()
    if ((r.isZero() or s.isZero()) == 1) return null

    // Bit 1 says that x of the point is r + n and not r, and bit 0 that y of the point is odd.
    val isAboveOrder = if (scalarFromBytes(x) == null) 1 else 0
    var recoveryId = 2 * isAboveOrder + point.y.isOdd()
    if (requiresLowS) {
        // -s belongs to the point with the other y.
        val isHigh = isAboveHalf(s)
        val negative = newScalar()
        negative.setToNegation(s)
        s.setToIf(isHigh, negative)
        recoveryId = recoveryId xor isHigh
    }
    return RecoverableSignature(r.toBytes() + s.toBytes(), recoveryId)
}
