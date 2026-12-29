package dev.eukleis.curves

import kotlin.jvm.JvmOverloads

/**
 * A private key of an elliptic curve in short Weierstrass form, y² = x³ + ax + b: what the
 * private keys of all such curves share.
 *
 * Eukleis has one such curve, secp256k1, and its private keys are [Secp256k1.PrivateKey]. Key
 * export, ECDH and ECDSA are written once in this class, so that another curve of this form,
 * such as P-256, gets the same functions.
 *
 * A private key is a number from 1 to n-1, where n is the order of the curve.
 *
 * Two objects are equal only when they are the same object. To find out whether two objects
 * hold the same key, compare their [toBytes] with `equalBytes` of `eukleis-core`.
 *
 * @param K the public keys of the curve
 * @param S the ECDSA signatures of the curve
 */
public abstract class WeierstrassPrivateKey<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor() {
    /** The public key that belongs to this private key. */
    public val publicKey: K
        get() = TODO()

    /**
     * The key as bytes, with the highest byte first: 32 bytes on secp256k1.
     *
     * Each call returns a new array, which the caller can overwrite after use.
     */
    public fun toBytes(): ByteArray = TODO()

    /**
     * Elliptic-curve Diffie-Hellman: the x-coordinate of this private key times
     * [peerPublicKey], which has 32 bytes on secp256k1.
     *
     * The owner of [peerPublicKey] gets the same bytes from their private key and the public key
     * of this one.
     *
     * The result is not a key. Derive keys from it with a key derivation function, such as
     * `hkdfSha256` of `eukleis-hashes`. noble's `getSharedSecret` returns the whole point in
     * compressed form: one byte, 02 or 03, and then this result.
     */
    public fun sharedSecret(peerPublicKey: K): ByteArray = TODO()

    /**
     * Signs the digest of [message] with ECDSA. The curve sets the hash function: on secp256k1
     * it is SHA-256.
     *
     * The nonce comes from the key and the digest, as RFC 6979 describes. So one key and one
     * message always give the same signature, and signing reads no random source.
     *
     * The signature has a recovery id. Its s follows the rule of the curve: on secp256k1, s is
     * at most half of n, and no argument turns that off.
     *
     * @param extraEntropy bytes that go into the nonce as the additional data of RFC 6979,
     * section 3.6, or null for none. On secp256k1 they are 32 bytes. With random bytes here, two
     * signatures of one message differ.
     * @throws IllegalArgumentException when [extraEntropy] does not have that size
     */
    // @Throws here and on signDigest: without the annotation, the exception ends a Swift program
    // that calls the function.
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    public fun sign(message: ByteArray, extraEntropy: ByteArray? = null): S = TODO()

    /**
     * Signs [digest] with ECDSA: the bytes that the caller computed from a message with a hash
     * function. On secp256k1 they are 32 bytes.
     *
     * Call it for a protocol that does not hash the message once with the hash function of
     * [sign]. Bitcoin hashes twice with SHA-256, and Ethereum hashes with Keccak-256. In every
     * other way it is [sign].
     *
     * @param extraEntropy bytes that go into the nonce, or null for none, as in [sign]
     * @throws IllegalArgumentException when [digest] or [extraEntropy] does not have its size
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    public fun signDigest(digest: ByteArray, extraEntropy: ByteArray? = null): S = TODO()

    /** A text that names the curve and holds no part of the key. */
    final override fun toString(): String = TODO()
}
