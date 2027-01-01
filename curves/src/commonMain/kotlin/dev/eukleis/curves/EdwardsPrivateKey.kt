package dev.eukleis.curves

import dev.eukleis.curves.edwards.EdwardsCurve
import dev.eukleis.curves.edwards.publicKeyOf
import dev.eukleis.curves.edwards.sign

/**
 * A private key for EdDSA, the signatures of RFC 8032 on an elliptic curve in Edwards form: what the
 * private keys of all such curves share.
 *
 * Eukleis has one such curve, edwards25519, and its private keys are [Ed25519.PrivateKey].
 *
 * Two objects are equal only when they are the same object. To find out whether two objects
 * hold the same key, compare their [toBytes] with `equalBytes` of `eukleis-core`.
 *
 * @param K the public keys of the curve
 */
// The constructor does not copy bytes, so the caller hands over an array that nobody else has, with
// the size of a private key.
public abstract class EdwardsPrivateKey<K : EdwardsPublicKey> internal constructor(
    private val curve: EdwardsCurve<*>,
    private val bytes: ByteArray,
    publicKeyFromBytes: (ByteArray) -> K,
) {
    /** The public key that belongs to this private key. The first use computes it. */
    public val publicKey: K by lazy { publicKeyFromBytes(curve.publicKeyOf(bytes)) }

    /**
     * The key as bytes: the 32 bytes that it was made from on edwards25519. RFC 8032 calls them the
     * private key, and other libraries call them the seed.
     *
     * Each call returns a new array, which the caller can overwrite after use.
     */
    public fun toBytes(): ByteArray = bytes.copyOf()

    /**
     * Signs [message], of any length. The signature has 64 bytes on edwards25519, and
     * [EdwardsPublicKey.verify] checks it.
     *
     * The signature holds no random part, so one key and one message always give the same one. The
     * function hashes the message itself. Do not pass a digest in place of the message, unless the
     * protocol says so.
     */
    public fun sign(message: ByteArray): ByteArray = curve.sign(bytes, publicKey.toBytes(), message)

    /** A text that names the signature scheme and holds no part of the key. */
    final override fun toString(): String = "${curve.name} private key"
}
