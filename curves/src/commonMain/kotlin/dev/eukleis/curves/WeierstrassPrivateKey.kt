package dev.eukleis.curves

import dev.eukleis.curves.weierstrass.WeierstrassCurve
import dev.eukleis.curves.weierstrass.publicKeyOf
import dev.eukleis.curves.weierstrass.requirePrivateKey
import dev.eukleis.curves.weierstrass.sharedSecret
import dev.eukleis.curves.weierstrass.signDigest
import dev.eukleis.hashes.sha256
import kotlin.jvm.JvmOverloads

/**
 * A private key of an elliptic curve in short Weierstrass form, y² = x³ + ax + b: what the
 * private keys of all such curves share.
 *
 * Eukleis has two such curves, and their private keys are [Secp256k1.PrivateKey] and
 * [P256.PrivateKey]. Key export, ECDH and ECDSA are written once in this class, so both curves
 * have the same functions.
 *
 * A private key is a number from 1 to n-1, where n is the order of the curve.
 *
 * Two objects are equal only when they are the same object. To find out whether two objects
 * hold the same key, compare their [toBytes] with `equalBytes` of `eukleis-core`.
 *
 * @param K the public keys of the curve
 * @param S the ECDSA signatures of the curve
 */
// The constructor does not copy bytes, so the caller hands over an array that nobody else has.
public abstract class WeierstrassPrivateKey<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor(
    private val curve: WeierstrassCurve<*, *>,
    private val bytes: ByteArray,
    publicKeyFromBytes: (ByteArray) -> K,
    private val signatureFromCompact: (ByteArray, Int?) -> S,
) {
    init {
        curve.requirePrivateKey(bytes)
    }

    /** The public key that belongs to this private key. The first use computes it. */
    public val publicKey: K by lazy { publicKeyFromBytes(curve.publicKeyOf(bytes)) }

    /**
     * The key as bytes, with the highest byte first: 32 bytes on both curves.
     *
     * Each call returns a new array, which the caller can overwrite after use.
     */
    public fun toBytes(): ByteArray = bytes.copyOf()

    /**
     * Elliptic-curve Diffie-Hellman: the x-coordinate of this private key times
     * [peerPublicKey], which has 32 bytes on both curves.
     *
     * The owner of [peerPublicKey] gets the same bytes from their private key and the public key
     * of this one.
     *
     * The result is not a key. Derive keys from it with a key derivation function, such as
     * `hkdfSha256` of `eukleis-hashes`. The same two key pairs always give the same result.
     *
     * noble's `getSharedSecret` returns the whole point in compressed form: one byte, 02 or 03,
     * and then this result.
     *
     * @throws IllegalArgumentException when [peerPublicKey] is a key of another curve. The
     * compiler refuses such a call, but a raw type in Java or an unchecked cast allows it.
     */
    // @Throws here, on sign and on signDigest: without the annotation, the exception ends a Swift
    // program that calls the function.
    @Throws(IllegalArgumentException::class)
    public fun sharedSecret(peerPublicKey: K): ByteArray =
        curve.sharedSecret(bytes, peerPublicKey.toBytes(compressed = false))

    /**
     * Signs the digest of [message] with ECDSA. The curve sets the hash function: on both curves
     * it is SHA-256.
     *
     * The nonce comes from the key and the digest, as RFC 6979 describes. So one key and one
     * message always give the same signature, and signing reads no random source.
     *
     * The signature has a recovery id. Its s follows the rule of the curve, and no argument
     * changes that. On secp256k1, s is at most half of n. On P-256, s is the number that ECDSA
     * gives, which is above half of n for about every second signature.
     *
     * @param extraEntropy bytes that go into the nonce as the additional data of RFC 6979,
     * section 3.6, or null for none. On both curves they are 32 bytes. With random bytes here,
     * two signatures of one message differ. That adds protection against an attacker who disturbs
     * the computation or measures it many times.
     * @throws IllegalArgumentException when [extraEntropy] does not have that size
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    public fun sign(message: ByteArray, extraEntropy: ByteArray? = null): S = signDigest(sha256(message), extraEntropy)

    /**
     * Signs [digest] with ECDSA: the bytes that the caller computed from a message with a hash
     * function. On both curves they are 32 bytes.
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
    public fun signDigest(digest: ByteArray, extraEntropy: ByteArray? = null): S {
        val signature = curve.signDigest(bytes, digest, extraEntropy)
        return signatureFromCompact(signature.compact, signature.recoveryId)
    }

    /** A text that names the curve and holds no part of the key. */
    final override fun toString(): String = "${curve.name} private key"
}
