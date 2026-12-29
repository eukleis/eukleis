package dev.eukleis.curves

import kotlin.jvm.JvmOverloads

/**
 * A public key of an elliptic curve in short Weierstrass form: a point of the curve other than
 * the point at infinity. The class holds what the public keys of all such curves share.
 *
 * Eukleis has one such curve, secp256k1, and its public keys are [Secp256k1.PublicKey].
 *
 * Two public keys are equal when they are the same point of the same curve.
 *
 * @param K the public keys of the curve, which is the class that extends this one
 * @param S the ECDSA signatures of the curve
 */
public abstract class WeierstrassPublicKey<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor() {
    /**
     * The key in the encoding of SEC 1.
     *
     * The compressed form is one byte, 02 or 03, and then x: 33 bytes on secp256k1. The
     * uncompressed form is the byte 04, then x, then y: 65 bytes on secp256k1.
     *
     * @param compressed whether to return the compressed form, which is the default
     */
    @JvmOverloads
    public fun toBytes(compressed: Boolean = true): ByteArray = TODO()

    // requireLowS has no default value. Swift gets no default arguments, and a caller there would
    // have to know the rule of the curve. So verify and verifyDigest each have a second function
    // without requireLowS. Both apply the rule of secp256k1, the only curve so far. A curve that
    // accepts a high s, such as P-256, needs its own rule there.
    //
    // Without @Throws, an exception ends a Swift program that calls the function.

    /**
     * Whether [signature] is an ECDSA signature of the digest of [message] by the private key of
     * this public key. The curve sets the hash function: on secp256k1 it is SHA-256.
     *
     * The curve also decides about a signature with a high s: on secp256k1 the answer is false.
     */
    public fun verify(signature: S, message: ByteArray): Boolean = verify(signature, message, requireLowS = true)

    /**
     * Whether [signature] is an ECDSA signature of the digest of [message] by the private key of
     * this public key, with [requireLowS] in place of the rule of the curve.
     *
     * @param requireLowS whether the answer is false for a signature with a high s. For every
     * valid signature (r, s), the pair (r, n - s) is valid too, and this rule accepts one of the
     * two. Pass false to accept signatures from a signer that does not keep s low.
     */
    public fun verify(signature: S, message: ByteArray, requireLowS: Boolean): Boolean = TODO()

    /**
     * Whether [signature] is an ECDSA signature of [digest] by the private key of this public
     * key. [digest] holds the bytes that the caller computed from a message with a hash function.
     * On secp256k1 they are 32 bytes. A signature with a high s gets the same answer as in
     * [verify].
     *
     * A digest that arrived together with the signature proves nothing: anyone can make a digest
     * and a signature that fit a given public key. Compute the digest from the message.
     *
     * @throws IllegalArgumentException when [digest] does not have its size
     */
    @Throws(IllegalArgumentException::class)
    public fun verifyDigest(signature: S, digest: ByteArray): Boolean = verifyDigest(signature, digest, requireLowS = true)

    /**
     * Whether [signature] is an ECDSA signature of [digest] by the private key of this public
     * key, with [requireLowS] in place of the rule of the curve. Compute [digest] from the
     * message here too.
     *
     * @param requireLowS whether the answer is false for a signature with a high s, as in
     * [verify]
     * @throws IllegalArgumentException when [digest] does not have its size
     */
    @Throws(IllegalArgumentException::class)
    public fun verifyDigest(signature: S, digest: ByteArray, requireLowS: Boolean): Boolean = TODO()

    /** Whether [other] is a public key of the same curve and the same point. */
    final override fun equals(other: Any?): Boolean = TODO()

    final override fun hashCode(): Int = TODO()

    /** A text with the name of the curve and the compressed form in hex digits. */
    final override fun toString(): String = TODO()
}
