package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.edwards.EdwardsCurve
import dev.eukleis.curves.edwards.VerificationKey
import dev.eukleis.curves.modular.ModularInteger

/**
 * A public key for EdDSA, the signatures of RFC 8032 on an elliptic curve in Edwards form: what the
 * public keys of all such curves share.
 *
 * Eukleis has one such curve, edwards25519, and its public keys are [Ed25519.PublicKey].
 *
 * Two public keys are equal when they have the same bytes and the same curve. The bytes are a part of
 * what a signer hashes. So two keys with other bytes are not equal, even when they are the same point.
 */
public abstract class EdwardsPublicKey internal constructor(
    private val curve: EdwardsCurve<*>,
    bytes: ByteArray,
) {
    private val key: VerificationKey<*> = verificationKey(curve, bytes)

    /** The key as bytes, 32 on edwards25519. They are the bytes that the key was made from. */
    public fun toBytes(): ByteArray = key.bytes.copyOf()

    /**
     * Whether [signature] is a signature of [message] by the private key of this public key.
     *
     * The answer is false for every [signature] that is not valid, also for one that does not have
     * 64 bytes.
     *
     * RFC 8032 leaves open whether some unusual signatures are valid, and libraries disagree about
     * them. The rules here are those of ZIP 215, which settle each case. So two programs that follow
     * them always agree, as the nodes of a blockchain have to. No function of Eukleis makes such a
     * signature or such a key. [verifyStrict] refuses most of them.
     */
    public fun verify(signature: ByteArray, message: ByteArray): Boolean = key.isSignature(signature, message, isStrict = false)

    /**
     * Whether [signature] is a signature of [message] by the private key of this public key, under
     * stricter rules than those of [verify].
     *
     * The function also refuses every signature for a public key of small order. There are eight
     * such points on edwards25519, and no private key belongs to them. For such a key, anyone can make a
     * signature that [verify] accepts for every message. So use this function when a signature has to
     * prove that its signer chose this message, and the public key comes from someone else.
     *
     * It also refuses a public key, or a point in the signature, that is not in the one encoding that
     * RFC 8032 allows. It accepts every signature that [EdwardsPrivateKey.sign] makes.
     */
    public fun verifyStrict(signature: ByteArray, message: ByteArray): Boolean = key.isSignature(signature, message, isStrict = true)

    /** Whether [other] is a public key of the same curve with the same bytes. */
    final override fun equals(other: Any?): Boolean =
        other is EdwardsPublicKey && curve === other.curve && key.bytes.contentEquals(other.key.bytes)

    final override fun hashCode(): Int = key.bytes.contentHashCode()

    /** A text with the name of the signature scheme and the bytes of the key in hex digits. */
    final override fun toString(): String = "${curve.name} public key ${bytesToHex(key.bytes)}"
}

// A function, because a constructor call cannot name the E of an EdwardsCurve<*>.
private fun <E : ModularInteger<E>> verificationKey(curve: EdwardsCurve<E>, bytes: ByteArray) = VerificationKey(curve, bytes)
