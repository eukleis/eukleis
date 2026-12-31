package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.core.randomBytes
import dev.eukleis.curves.secp256k1.Curve
import dev.eukleis.curves.secp256k1.decodeXOnlyPublicKey
import dev.eukleis.curves.secp256k1.signSchnorr
import dev.eukleis.curves.secp256k1.verifySchnorr
import dev.eukleis.curves.weierstrass.copyOfPrivateKey
import dev.eukleis.curves.weierstrass.derToCompact
import dev.eukleis.curves.weierstrass.newPrivateKey
import dev.eukleis.curves.weierstrass.xOf
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic

/**
 * The elliptic curve secp256k1, which Bitcoin, Ethereum and Nostr use: keys, ECDSA, ECDH and the
 * Schnorr signatures of BIP-340.
 *
 * ```
 * val privateKey = Secp256k1.PrivateKey.generate()
 * val signature = privateKey.sign(message)
 * val valid = privateKey.publicKey.verify(signature, message)
 * ```
 *
 * In the texts below, p is the size of the field of the curve and n is the order of the curve.
 */
// Each function below carries @Throws for the exceptions that its KDoc names. Without the
// annotation, such an exception ends a Swift program that calls the function.
public object Secp256k1 {
    /**
     * A private key of secp256k1: a number from 1 to n-1.
     *
     * [WeierstrassPrivateKey] has the public key, the export, ECDH and ECDSA. This class adds
     * the Schnorr signatures of BIP-340.
     */
    public class PrivateKey private constructor(private val bytes: ByteArray) :
        WeierstrassPrivateKey<PublicKey, Signature>(Curve, bytes, PublicKey::fromBytes, Signature::fromCompact) {
        /** The public key that BIP-340 uses: the x-coordinate of [publicKey]. The first use computes it. */
        public val xOnlyPublicKey: XOnlyPublicKey by lazy {
            XOnlyPublicKey.fromBytes(xOf(publicKey.toBytes(compressed = false)))
        }

        /**
         * Signs [message] with the Schnorr signature of BIP-340. The signature has 64 bytes, and
         * [XOnlyPublicKey.verify] checks it. A message of any length is valid.
         *
         * BIP-340 mixes 32 bytes into the nonce. They are new bytes from `randomBytes` of
         * `eukleis-core`, so two signatures of one message differ.
         *
         * The function verifies the new signature before it returns it, as BIP-340 recommends. A
         * signature that is not valid can give the private key away, so the function throws an
         * exception in place of returning one.
         *
         * @throws IllegalStateException when the platform has no secure random source, or when
         * the new signature is not valid
         */
        // Not a default of auxRand below: Swift gets no default arguments, and a caller there
        // would have to make the random bytes.
        @Throws(IllegalStateException::class)
        public fun signSchnorr(message: ByteArray): ByteArray = signSchnorr(message, randomBytes(32))

        /**
         * Signs [message] with the Schnorr signature of BIP-340, with [auxRand] in place of new
         * random bytes. In every other way it is the function without [auxRand].
         *
         * @param auxRand 32 bytes that BIP-340 mixes into the nonce. With the same [auxRand], one
         * key and one message always give the same signature. BIP-340 recommends random bytes,
         * because they add protection against side-channel attacks.
         * @throws IllegalArgumentException when [auxRand] does not have 32 bytes
         * @throws IllegalStateException when the new signature is not valid
         */
        @Throws(IllegalArgumentException::class, IllegalStateException::class)
        public fun signSchnorr(message: ByteArray, auxRand: ByteArray): ByteArray =
            signSchnorr(bytes, publicKey.toBytes(compressed = false), message, auxRand)

        public companion object {
            /**
             * A new private key from `randomBytes` of `eukleis-core`. Every number from 1 to n-1
             * is equally likely.
             *
             * @throws IllegalStateException when the platform has no secure random source, or when
             * the source gives no number from 1 to n-1 in 8 tries, which means that it is broken
             */
            @JvmStatic
            @Throws(IllegalStateException::class)
            public fun generate(): PrivateKey = PrivateKey(Curve.newPrivateKey { randomBytes(32) })

            /**
             * The private key that [bytes] hold: 32 bytes, with the highest byte first, of a
             * number from 1 to n-1.
             *
             * @throws IllegalArgumentException when [bytes] have another length, or hold 0 or a
             * number of n or more. The message of the exception holds none of the bytes.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PrivateKey = PrivateKey(copyOfPrivateKey(bytes))
        }
    }

    /**
     * A public key of secp256k1 for ECDSA and ECDH: a point of the curve other than the point
     * at infinity.
     *
     * [WeierstrassPublicKey] has the encoding and the verification.
     */
    public class PublicKey private constructor(bytes: ByteArray) :
        WeierstrassPublicKey<PublicKey, Signature>(Curve, bytes) {
        public companion object {
            /**
             * The public key that [bytes] hold in the encoding of SEC 1: 33 bytes in compressed
             * form, or 65 bytes in uncompressed form.
             *
             * @throws IllegalArgumentException when [bytes] have another length, when the first
             * byte is not 02 or 03 in 33 bytes or 04 in 65 bytes, when a coordinate is p or more,
             * or when the point is not on the curve. So the hybrid forms, which start with 06 or
             * 07, are refused, and so is every encoding of the point at infinity.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PublicKey = PublicKey(bytes)
        }
    }

    /**
     * An ECDSA signature of secp256k1.
     *
     * [EcdsaSignature] has the encodings and the recovery of the public key. A Schnorr signature
     * of BIP-340 is not of this class: it is an array of 64 bytes.
     */
    public class Signature private constructor(compact: ByteArray, recoveryId: Int?) :
        EcdsaSignature<PublicKey, Signature>(Curve, compact, recoveryId, PublicKey::fromBytes) {
        public companion object {
            /**
             * The signature that [bytes] hold in compact form: r and then s, 32 bytes each, with
             * the highest byte first.
             *
             * A high s is valid here. [WeierstrassPublicKey.verify] decides whether to accept it.
             *
             * @param recoveryId the recovery id that came with the signature, from 0 to 3, or
             * null for none
             * @throws IllegalArgumentException when [bytes] do not have 64 bytes, when r or s is
             * 0 or is n or more, or when [recoveryId] is outside its range
             */
            @JvmStatic
            @JvmOverloads
            @Throws(IllegalArgumentException::class)
            public fun fromCompact(bytes: ByteArray, recoveryId: Int? = null): Signature =
                Signature(bytes.copyOf(), recoveryId)

            /**
             * The signature that [bytes] hold in ASN.1 DER: a sequence of the two integers r and
             * s.
             *
             * Only DER is valid. The function refuses a length that is not in its shortest form,
             * which BER allows. It also refuses an integer with a zero byte that it does not
             * need, an integer without a byte, a negative integer and bytes after the sequence.
             *
             * A high s is valid here. [WeierstrassPublicKey.verify] decides whether to accept it.
             *
             * @param recoveryId the recovery id that came with the signature, from 0 to 3, or
             * null for none
             * @throws IllegalArgumentException when [bytes] are not such an encoding, when r or s
             * is 0 or is n or more, or when [recoveryId] is outside its range
             */
            @JvmStatic
            @JvmOverloads
            @Throws(IllegalArgumentException::class)
            public fun fromDer(bytes: ByteArray, recoveryId: Int? = null): Signature =
                Signature(derToCompact(bytes), recoveryId)
        }
    }

    /**
     * A public key as BIP-340 defines it: the x-coordinate of a point of the curve, in 32 bytes.
     * It stands for the point with that x and an even y.
     *
     * Two such keys are equal when they have the same x.
     */
    // point is the point with an even y, in the uncompressed form of SEC 1.
    public class XOnlyPublicKey private constructor(private val point: ByteArray) {
        /** The x-coordinate as 32 bytes, with the highest byte first. */
        public fun toBytes(): ByteArray = xOf(point)

        /**
         * Whether [signature] is a BIP-340 signature of [message] by the private key of this
         * public key.
         *
         * The answer is false for every [signature] that is not valid, also for one that does
         * not have 64 bytes.
         */
        public fun verify(signature: ByteArray, message: ByteArray): Boolean = verifySchnorr(point, signature, message)

        /** Whether [other] is an x-only public key with the same x. */
        override fun equals(other: Any?): Boolean = other is XOnlyPublicKey && point.contentEquals(other.point)

        override fun hashCode(): Int = point.contentHashCode()

        /** A text with the name of the curve and the 32 bytes in hex digits. */
        override fun toString(): String = "${Curve.name} x-only public key ${bytesToHex(toBytes())}"

        public companion object {
            /**
             * The public key that [bytes] hold: 32 bytes, with the highest byte first, of the
             * x-coordinate of a point of the curve.
             *
             * @throws IllegalArgumentException when [bytes] have another length, when the number
             * is p or more, or when no point of the curve has this x
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): XOnlyPublicKey = XOnlyPublicKey(decodeXOnlyPublicKey(bytes))
        }
    }
}
