package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.weierstrass.WeierstrassCurve
import dev.eukleis.curves.weierstrass.compress
import dev.eukleis.curves.weierstrass.decodePoint
import dev.eukleis.curves.weierstrass.encodePoint
import dev.eukleis.curves.weierstrass.verifyDigest
import dev.eukleis.hashes.sha256
import kotlin.jvm.JvmOverloads

/**
 * A public key of an elliptic curve in short Weierstrass form: a point of the curve other than
 * the point at infinity. The class holds what the public keys of all such curves share.
 *
 * Eukleis has two such curves, and their public keys are [Secp256k1.PublicKey] and
 * [P256.PublicKey].
 *
 * Two public keys are equal when they are the same point of the same curve.
 *
 * @param K the public keys of the curve, which is the class that extends this one
 * @param S the ECDSA signatures of the curve
 */
// bytes are the key in one of its two forms.
public abstract class WeierstrassPublicKey<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor(
    private val curve: WeierstrassCurve<*, *>,
    bytes: ByteArray,
) {
    private val uncompressed: ByteArray = encodePoint(curve.decodePoint(bytes))

    /**
     * The key in the encoding of SEC 1.
     *
     * The compressed form is one byte, 02 or 03, and then x: 33 bytes on both curves. The
     * uncompressed form is the byte 04, then x, then y: 65 bytes on both curves.
     *
     * @param compressed whether to return the compressed form, which is the default
     */
    @JvmOverloads
    public fun toBytes(compressed: Boolean = true): ByteArray =
        if (compressed) compress(uncompressed) else uncompressed.copyOf()

    // requireLowS has no default value. Swift gets no default arguments, and a caller there would
    // have to know the rule of the curve. So verify and verifyDigest each have a second function
    // without requireLowS.
    //
    // Without @Throws, an exception ends a Swift program that calls the function.

    /**
     * Whether [signature] is an ECDSA signature of the digest of [message] by the private key of
     * this public key. The curve sets the hash function: on both curves it is SHA-256.
     *
     * The curve also decides about a signature with a high s. On secp256k1 the answer is false. On
     * P-256 a high s is as good as a low one, because other signers for P-256 do not keep s low.
     */
    public fun verify(signature: S, message: ByteArray): Boolean = verify(signature, message, curve.requiresLowS)

    /**
     * Whether [signature] is an ECDSA signature of the digest of [message] by the private key of
     * this public key, with [requireLowS] in place of the rule of the curve.
     *
     * @param requireLowS whether the answer is false for a signature with a high s. For every
     * valid signature (r, s), the pair (r, n - s) is valid too, and this rule accepts one of the
     * two. Pass false to accept signatures from a signer that does not keep s low.
     */
    public fun verify(signature: S, message: ByteArray, requireLowS: Boolean): Boolean =
        verifyDigest(signature, sha256(message), requireLowS)

    /**
     * Whether [signature] is an ECDSA signature of [digest] by the private key of this public
     * key. [digest] holds the bytes that the caller computed from a message with a hash function.
     * On both curves they are 32 bytes. A signature with a high s gets the same answer as in
     * [verify].
     *
     * A digest that arrived together with the signature proves nothing: anyone can make a digest
     * and a signature that fit a given public key. Compute the digest from the message.
     *
     * @throws IllegalArgumentException when [digest] does not have its size
     */
    @Throws(IllegalArgumentException::class)
    public fun verifyDigest(signature: S, digest: ByteArray): Boolean = verifyDigest(signature, digest, curve.requiresLowS)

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
    public fun verifyDigest(signature: S, digest: ByteArray, requireLowS: Boolean): Boolean =
        curve.verifyDigest(uncompressed, digest, signature.toCompact(), requireLowS)

    /** Whether [other] is a public key of the same curve and the same point. */
    final override fun equals(other: Any?): Boolean =
        other is WeierstrassPublicKey<*, *> && curve === other.curve && uncompressed.contentEquals(other.uncompressed)

    final override fun hashCode(): Int = uncompressed.contentHashCode()

    /** A text with the name of the curve and the compressed form in hex digits. */
    final override fun toString(): String = "${curve.name} public key ${bytesToHex(toBytes())}"
}
