package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.weierstrass.WeierstrassCurve
import dev.eukleis.curves.weierstrass.compactToDer
import dev.eukleis.curves.weierstrass.hasLowS
import dev.eukleis.curves.weierstrass.recoverPublicKey
import dev.eukleis.curves.weierstrass.requireSignature
import dev.eukleis.hashes.sha256

/**
 * An ECDSA signature of an elliptic curve in short Weierstrass form: two numbers r and s, each
 * from 1 to n-1, where n is the order of the curve. A signature can also have a recovery id.
 * The class holds what the signatures of all such curves share.
 *
 * Eukleis has two such curves, and their signatures are [Secp256k1.Signature] and
 * [P256.Signature].
 *
 * Two signatures are equal when they are of the same curve and have the same r, the same s and
 * the same recovery id. A signature without a recovery id is not equal to one that has it.
 *
 * @param K the public keys of the curve
 * @param S the signatures of the curve, which is the class that extends this one
 */
// The constructor does not copy compact, so the caller hands over an array that nobody else has.
public abstract class EcdsaSignature<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor(
    private val curve: WeierstrassCurve<*, *>,
    private val compact: ByteArray,
    /**
     * A number from 0 to 3 that tells which of the public keys that fit r and s is the signer's,
     * or null when the signature has none.
     *
     * A signature from signing has one. A signature read from bytes has the one that the caller
     * passed with the bytes.
     */
    public val recoveryId: Int?,
    private val publicKeyFromBytes: (ByteArray) -> K,
) {
    init {
        curve.requireSignature(compact)
        require(recoveryId == null || recoveryId in 0..3) { "a recovery id is a number from 0 to 3, not $recoveryId" }
    }

    /**
     * Whether s is at most half of n.
     *
     * For every valid signature (r, s), the pair (r, n - s) is valid too, and exactly one of the
     * two has a low s. Some rules accept only that one: Bitcoin nodes relay only a transaction
     * whose signatures have a low s, and an Ethereum transaction must have one. Bitcoin blocks and
     * the `ecrecover` contract of Ethereum accept both.
     */
    public val isLowS: Boolean
        get() = curve.hasLowS(compact)

    /**
     * r and then s, each as a number with the highest byte first: 64 bytes on both curves.
     *
     * The recovery id is not part of the result.
     */
    public fun toCompact(): ByteArray = compact.copyOf()

    /**
     * The signature in ASN.1 DER: a sequence of the two integers r and s. On both curves it has at
     * most 72 bytes.
     *
     * The recovery id is not part of the result.
     */
    public fun toDer(): ByteArray = compactToDer(compact)

    // @Throws on the two functions below: without the annotation, an exception that the KDoc
    // names ends a Swift program that calls the function.

    /**
     * The public key whose private key made this signature of the digest of [message]. The curve
     * sets the hash function: on both curves it is SHA-256.
     *
     * The function cannot tell whether [message] is the one that was signed. For another
     * message it returns another public key and no error. So compare the result with the public key
     * or the address that you expect.
     *
     * It accepts a high s on every curve, also where [WeierstrassPublicKey.verify] refuses one. A
     * protocol that allows only a low s has to check [isLowS] too.
     *
     * @throws IllegalStateException when the signature has no [recoveryId]
     * @throws IllegalArgumentException when r, s and the recovery id give no public key
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun recoverPublicKey(message: ByteArray): K = recoverPublicKeyFromDigest(sha256(message))

    /**
     * The public key whose private key made this signature of [digest]: the bytes that the caller
     * computed from a message with a hash function. On both curves they are 32 bytes. In every
     * other way it is [recoverPublicKey].
     *
     * A digest that arrived together with the signature proves nothing: anyone can make a digest,
     * a signature and a recovery id that give a public key of their choice. Compute the digest
     * from the message.
     *
     * @throws IllegalStateException when the signature has no [recoveryId]
     * @throws IllegalArgumentException when [digest] does not have its size, or when r, s and the
     * recovery id give no public key
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun recoverPublicKeyFromDigest(digest: ByteArray): K {
        val recoveryId = checkNotNull(recoveryId) { "the signature has no recovery id" }
        return publicKeyFromBytes(curve.recoverPublicKey(compact, recoveryId, digest))
    }

    /** Whether [other] is a signature of the same curve with the same r, s and recovery id. */
    final override fun equals(other: Any?): Boolean =
        other is EcdsaSignature<*, *> && curve === other.curve && compact.contentEquals(other.compact) &&
            recoveryId == other.recoveryId

    final override fun hashCode(): Int = 31 * compact.contentHashCode() + (recoveryId ?: -1)

    /** A text with the name of the curve, the compact form in hex digits and the recovery id. */
    final override fun toString(): String =
        "${curve.name} signature ${bytesToHex(compact)}" + if (recoveryId == null) "" else ", recovery id $recoveryId"
}
