package dev.eukleis.curves

import dev.eukleis.curves.montgomery.MontgomeryCurve
import dev.eukleis.curves.montgomery.publicKeyOf
import dev.eukleis.curves.montgomery.sharedSecret

/**
 * A private key for the key exchange of RFC 7748 on an elliptic curve in Montgomery form,
 * v² = u³ + A·u² + u: what the private keys of all such curves share.
 *
 * Eukleis has one such curve, Curve25519, and its private keys are [X25519.PrivateKey].
 *
 * Two objects are equal only when they are the same object. To find out whether two objects
 * hold the same key, compare their [toBytes] with `equalBytes` of `eukleis-core`.
 *
 * @param K the public keys of the curve
 */
// The constructor does not copy bytes, so the caller hands over an array that nobody else has, with
// the size of a private key.
public abstract class MontgomeryPrivateKey<K : MontgomeryPublicKey> internal constructor(
    private val curve: MontgomeryCurve<*>,
    private val bytes: ByteArray,
    publicKeyFromBytes: (ByteArray) -> K,
) {
    /** The public key that belongs to this private key. The first use computes it. */
    public val publicKey: K by lazy { publicKeyFromBytes(curve.publicKeyOf(bytes)) }

    /**
     * The key as bytes, with the lowest byte first: 32 bytes on Curve25519. They are the bytes that
     * the key was made from, also in the bits that the key exchange ignores.
     *
     * Each call returns a new array, which the caller can overwrite after use.
     */
    public fun toBytes(): ByteArray = bytes.copyOf()

    /**
     * Elliptic-curve Diffie-Hellman: the u-coordinate of this private key times [peerPublicKey],
     * with the lowest byte first. It has 32 bytes on Curve25519.
     *
     * The owner of [peerPublicKey] gets the same bytes from their private key and the public key
     * of this one.
     *
     * The result is not a key. Derive keys from it with a key derivation function, such as
     * `hkdfSha256` of `eukleis-hashes`. The same two key pairs always give the same result.
     *
     * The result is never 0, so the check for an all-zero value in RFC 7748, section 6, is not
     * needed. Only public keys of low order give 0, and no object holds one.
     */
    // With a second curve, this has to refuse a key of the other one: a raw type in Java or an
    // unchecked cast allows such a call.
    public fun sharedSecret(peerPublicKey: K): ByteArray = curve.sharedSecret(bytes, peerPublicKey.toBytes())

    /** A text that names the key exchange and holds no part of the key. */
    final override fun toString(): String = "${curve.name} private key"
}
