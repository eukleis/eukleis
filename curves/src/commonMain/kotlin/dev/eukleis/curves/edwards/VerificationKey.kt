package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.hashes.Sha512

/**
 * A public key of EdDSA on [curve]: a point A, and the bytes that it came in.
 *
 * The constructor throws an [IllegalArgumentException] when [publicKey] has another size or is no
 * point of the curve. It accepts an encoding that is not canonical, and a point of small order.
 */
internal class VerificationKey<E : ModularInteger<E>>(private val curve: EdwardsCurve<E>, publicKey: ByteArray) {
    /** The bytes of the key. The signer hashed them, so they have to stay as they came. */
    val bytes: ByteArray

    private val isCanonical: Boolean

    /** -A */
    private val negative = curve.newPoint()

    init {
        require(publicKey.size == BYTES) { "a public key has $BYTES bytes, not ${publicKey.size}" }
        bytes = publicKey.copyOf()
        val decoded = requireNotNull(curve.decodePoint(bytes)) { "the public key is not a point of the curve" }
        isCanonical = decoded.isCanonical
        negative.setToNegation(decoded.point)
    }

    /**
     * Whether [signature] is one of [message] by the private key of this public key. None of the
     * three is a secret.
     *
     * Without [isStrict], the rules are those of ZIP 215. With it, the encodings of A and R also have to
     * be canonical, and A must not have a small order.
     */
    fun isSignature(signature: ByteArray, message: ByteArray, isStrict: Boolean): Boolean {
        if (signature.size != 2 * BYTES) return false
        // The only read of the caller's array, which another thread can change during the call. R goes
        // into the hash and into the equation.
        val encodedR = signature.copyOf()
        val s = encodedR.copyOfRange(BYTES, 2 * BYTES)
        s.reverse()
        if (!curve.scalars.isBelowOrder(s)) return false
        val r = curve.decodePoint(encodedR.copyOf(BYTES)) ?: return false
        // No test can show what !isCanonical adds. A point with a second encoding has a small order, or a
        // y below 2^255 - p. Nobody knows a private key for the latter, so there is no valid signature.
        if (isStrict && (!isCanonical || !r.isCanonical || curve.hasSmallOrder(negative))) return false

        val challenge = curve.scalarOfDigest(Sha512().update(encodedR, 0, BYTES).update(bytes).update(message).digest())
        // 8·S·B = 8·R + 8·k·A. Without the 8, the answer for some points would depend on how the
        // verifier computes the two sides. With it, all verifiers of ZIP 215 agree.
        val difference = curve.multiplyAndAddVariableTime(s, challenge, negative)
        r.point.setToNegation(r.point)
        PointArithmetic(curve).add(difference, difference, r.point)
        return curve.hasSmallOrder(difference)
    }
}

/** Whether 8·[point] is the identity. The point is no secret. */
private fun <E : ModularInteger<E>> EdwardsCurve<E>.hasSmallOrder(point: Point<E>): Boolean {
    val arithmetic = PointArithmetic(this)
    val multiple = newPoint()
    multiple.setTo(point)
    repeat(3) { arithmetic.double(multiple, multiple) }
    return multiple.isIdentity() == 1
}
