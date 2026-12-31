package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.weierstrass.Point
import dev.eukleis.curves.weierstrass.decodePoint
import dev.eukleis.curves.weierstrass.encodePoint
import dev.eukleis.curves.weierstrass.multiply
import dev.eukleis.curves.weierstrass.multiplyAndAddVariableTime
import dev.eukleis.curves.weierstrass.multiplyBase
import dev.eukleis.curves.weierstrass.pointWithX
import dev.eukleis.hashes.Sha256
import dev.eukleis.hashes.sha256
import kotlin.experimental.xor

// The Schnorr signatures of BIP-340, which exist for secp256k1 only. The names d, e, k, P, R, r and
// s are those of BIP-340.

/** The hash function that BIP-340 uses for one purpose, which [tag] names. */
private class TaggedHash(tag: String) {
    /** The digest of the tag, twice. That is one whole block, so each hash saves its computation. */
    private val start = sha256(tag.encodeToByteArray()).let { Sha256().update(it).update(it) }

    fun digest(vararg parts: ByteArray): ByteArray {
        val hash = start.copy()
        for (part in parts) hash.update(part)
        return hash.digest()
    }
}

private val auxHash = TaggedHash("BIP0340/aux")

private val nonceHash = TaggedHash("BIP0340/nonce")

private val challengeHash = TaggedHash("BIP0340/challenge")

/**
 * The point with an even y whose x is the number in the 32 bytes of [x], in the uncompressed form
 * of SEC 1. This is the point that an x-only public key stands for.
 *
 * It throws an [IllegalArgumentException] when [x] has another length or no point has this x.
 */
internal fun decodeXOnlyPublicKey(x: ByteArray): ByteArray {
    require(x.size == BYTES) { "an x-only public key has $BYTES bytes, not ${x.size}" }
    val number = requireNotNull(Curve.fieldElementFromBytes(x, 0)) { "x of the public key is p or more" }
    return encodePoint(requireNotNull(Curve.pointWithX(number, isOdd = 0)) { "no point of ${Curve.name} has the x of the public key" })
}

/**
 * The signature of [message], which has 64 bytes: x of the point R, and s.
 *
 * It throws an [IllegalArgumentException] when [auxRand] does not have its size, and an
 * [IllegalStateException] when the signature is not valid for [publicKey].
 *
 * @param privateKey a number from 1 to n-1
 * @param publicKey the point of [privateKey], in one of the two forms of SEC 1. y can be odd.
 */
internal fun signSchnorr(privateKey: ByteArray, publicKey: ByteArray, message: ByteArray, auxRand: ByteArray): ByteArray {
    require(auxRand.size == BYTES) { "the auxiliary random data has $BYTES bytes, not ${auxRand.size}" }
    // The only read of the caller's array, which another thread can change during the call. The
    // nonce and the challenge both come from the message. If they came from two reads, one nonce
    // could sign two messages, and two such signatures give the private key away.
    val ownMessage = message.copyOf()
    val key = Curve.decodePoint(publicKey)
    val x = key.x.toBytes()

    // The private key of the point with an even y
    val d = checkNotNull(Curve.scalarFromBytes(privateKey))
    negateIf(key.y.isOdd(), d)

    val masked = d.toBytes()
    val mask = auxHash.digest(auxRand)
    for (index in masked.indices) masked[index] = masked[index] xor mask[index]
    val random = nonceHash.digest(masked, x, ownMessage)
    masked.fill(0)
    val k = Curve.scalarFromBytesReduced(random)
    random.fill(0)

    val point = Curve.multiplyBase(k)
    point.normalize()
    negateIf(point.y.isOdd(), k)
    val r = point.x.toBytes()

    // s = k + e·d
    val s = Curve.scalarFromBytesReduced(challengeHash.digest(r, x, ownMessage))
    s.setToProduct(s, d)
    s.setToSum(s, k)
    d.clear()
    k.clear()
    val bytesOfS = s.toBytes()
    s.clear()
    val signature = r + bytesOfS
    bytesOfS.fill(0)

    // An error in the computation, which an attacker can cause with heat or a laser, gives a wrong
    // signature, and that can give the private key away. So the signature counts as a secret until
    // this check has passed: the multiplications are the ones for secret scalars, this function has
    // overwritten its other copies of s, and it overwrites the signature when the check fails. The
    // check also refuses the nonce 0, whose point is the identity.
    if (key.y.isOdd() == 1) key.y.setToNegation(key.y)
    val isValid = isSchnorrSignature(key, signature, ownMessage) { ofBase, ofKey ->
        val sum = Curve.multiply(ofKey, key)
        Curve.newArithmetic().add(sum, sum, Curve.multiplyBase(ofBase))
        sum
    }
    if (!isValid) {
        signature.fill(0)
        error("the new signature is not valid, so its computation went wrong")
    }
    return signature
}

/**
 * Whether [signature] is one of [message] by the private key of [publicKey], which is the point of
 * an x-only public key in one of the two forms of SEC 1. None of the three is a secret.
 */
internal fun verifySchnorr(publicKey: ByteArray, signature: ByteArray, message: ByteArray): Boolean {
    if (signature.size != 2 * BYTES) return false
    // The only read of the caller's array, which another thread can change during the call. r goes
    // into the challenge and into the comparison. With two reads, whoever writes to the array
    // could make two values of r pass that belong to no valid signature.
    val ownSignature = signature.copyOf()
    val key = Curve.decodePoint(publicKey)
    return isSchnorrSignature(key, ownSignature, message) { ofBase, ofKey ->
        Curve.multiplyAndAddVariableTime(ofBase, ofKey, key)
    }
}

/**
 * Whether the 64 bytes of [signature] are one of [message] by the private key of [key], a point
 * with an even y whose z is 1. [multiplyAndAdd] returns its first argument times G plus its second
 * one times [key].
 */
// inline, so that signSchnorr has no call that leads to the variable-time multiplication.
private inline fun isSchnorrSignature(
    key: Point<FieldElement>,
    signature: ByteArray,
    message: ByteArray,
    multiplyAndAdd: (Scalar, Scalar) -> Point<FieldElement>,
): Boolean {
    val r = Curve.fieldElementFromBytes(signature, 0) ?: return false
    val s = Curve.scalarFromBytes(signature, BYTES) ?: return false

    // R = s·G - e·P
    val e = Curve.scalarFromBytesReduced(challengeHash.digest(signature.copyOf(BYTES), key.x.toBytes(), message))
    e.setToNegation(e)
    val point = multiplyAndAdd(s, e)
    // signSchnorr calls this before it knows that s may leave the function.
    s.clear()
    // normalize returns 0 for the identity, which has no x and no y.
    return (point.normalize() and (1 - point.y.isOdd()) and point.x.isEqualTo(r)) == 1
}

/** Sets [scalar] to its negative when [condition] is 1, and leaves it as it is when it is 0. */
private fun negateIf(condition: Int, scalar: Scalar) {
    val negative = Scalar()
    negative.setToNegation(scalar)
    scalar.setToIf(condition, negative)
    negative.clear()
}
