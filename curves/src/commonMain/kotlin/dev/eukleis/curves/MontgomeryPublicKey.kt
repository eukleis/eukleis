package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.montgomery.MontgomeryCurve
import dev.eukleis.curves.montgomery.canonicalPublicKey

/**
 * A public key for the key exchange of RFC 7748 on an elliptic curve in Montgomery form,
 * v² = u³ + A·u² + u: the u-coordinate of a point. The class holds what the public keys of all
 * such curves share.
 *
 * Eukleis has one such curve, Curve25519, and its public keys are [X25519.PublicKey].
 *
 * Two public keys are equal when they are the same u-coordinate on the same curve. On Curve25519,
 * each u-coordinate has at least two encodings, because the highest bit does not count. So two
 * equal keys can have different [toBytes].
 */
public abstract class MontgomeryPublicKey internal constructor(
    private val curve: MontgomeryCurve<*>,
    bytes: ByteArray,
) {
    private val bytes: ByteArray = bytes.copyOf()
    private val canonical: ByteArray = curve.canonicalPublicKey(this.bytes)

    /**
     * The key as bytes, with the lowest byte first: 32 bytes on Curve25519. They are the bytes that
     * the key was made from. A protocol that hashes the public keys needs them as they arrived.
     */
    public fun toBytes(): ByteArray = bytes.copyOf()

    /** Whether [other] is a public key of the same curve with the same u-coordinate. */
    final override fun equals(other: Any?): Boolean =
        other is MontgomeryPublicKey && curve === other.curve && canonical.contentEquals(other.canonical)

    final override fun hashCode(): Int = canonical.contentHashCode()

    /** A text with the name of the key exchange and the bytes of the key in hex digits. */
    final override fun toString(): String = "${curve.name} public key ${bytesToHex(bytes)}"
}
