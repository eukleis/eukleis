package dev.eukleis.curves

/**
 * An ECDSA signature of an elliptic curve in short Weierstrass form: two numbers r and s, each
 * from 1 to n-1, where n is the order of the curve. A signature can also have a recovery id.
 * The class holds what the signatures of all such curves share.
 *
 * Eukleis has one such curve, secp256k1, and its signatures are [Secp256k1.Signature].
 *
 * Two signatures are equal when they are of the same curve and have the same r, the same s and
 * the same recovery id. A signature without a recovery id is not equal to one that has it.
 *
 * @param K the public keys of the curve
 * @param S the signatures of the curve, which is the class that extends this one
 */
public abstract class EcdsaSignature<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> internal constructor() {
    /**
     * A number from 0 to 3 that tells which of the public keys that fit r and s is the signer's,
     * or null when the signature has none.
     *
     * A signature from signing has one. A signature read from bytes has the one that the caller
     * passed with the bytes.
     */
    public val recoveryId: Int?
        get() = TODO()

    /**
     * Whether s is at most half of n.
     *
     * For every valid signature (r, s), the pair (r, n - s) is valid too, and exactly one of the
     * two has a low s. Some rules accept only that one: Bitcoin nodes relay only a transaction
     * whose signatures have a low s, and an Ethereum transaction must have one. Bitcoin blocks and
     * the `ecrecover` contract of Ethereum accept both.
     */
    public val isLowS: Boolean
        get() = TODO()

    /**
     * r and then s, each as a number with the highest byte first: 64 bytes on secp256k1.
     *
     * The recovery id is not part of the result.
     */
    public fun toCompact(): ByteArray = TODO()

    /**
     * The signature in ASN.1 DER: a sequence of the two integers r and s. On secp256k1 it has at
     * most 72 bytes.
     *
     * The recovery id is not part of the result.
     */
    public fun toDer(): ByteArray = TODO()

    // @Throws on the two functions below: a signature from another party can be one that gives
    // no public key. Without the annotation, the exception ends a Swift program.

    /**
     * The public key whose private key made this signature of the digest of [message]. The curve
     * sets the hash function: on secp256k1 it is SHA-256.
     *
     * The function cannot tell whether [message] is the one that was signed. For another
     * message it returns another public key and no error.
     *
     * @throws IllegalStateException when the signature has no [recoveryId]
     * @throws IllegalArgumentException when r, s and the recovery id give no public key
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun recoverPublicKey(message: ByteArray): K = TODO()

    /**
     * The public key whose private key made this signature of [digest]: the bytes that the caller
     * computed from a message with a hash function. On secp256k1 they are 32 bytes. In every
     * other way it is [recoverPublicKey].
     *
     * @throws IllegalStateException when the signature has no [recoveryId]
     * @throws IllegalArgumentException when [digest] does not have its size, or when r, s and the
     * recovery id give no public key
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun recoverPublicKeyFromDigest(digest: ByteArray): K = TODO()

    /** Whether [other] is a signature of the same curve with the same r, s and recovery id. */
    final override fun equals(other: Any?): Boolean = TODO()

    final override fun hashCode(): Int = TODO()

    /** A text with the name of the curve, the compact form in hex digits and the recovery id. */
    final override fun toString(): String = TODO()
}
