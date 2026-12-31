package dev.eukleis.curves

import dev.eukleis.core.randomBytes
import dev.eukleis.curves.p256.Curve
import dev.eukleis.curves.weierstrass.copyOfPrivateKey
import dev.eukleis.curves.weierstrass.derToCompact
import dev.eukleis.curves.weierstrass.newPrivateKey
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic

/**
 * The elliptic curve P-256 of NIST, also named secp256r1 and prime256v1: keys, ECDSA and ECDH.
 * TLS and passkeys use it, and so does the ES256 algorithm of JSON Web Tokens.
 *
 * ```
 * val privateKey = P256.PrivateKey.generate()
 * val signature = privateKey.sign(message)
 * val valid = privateKey.publicKey.verify(signature, message)
 * ```
 *
 * In the texts below, p is the size of the field of the curve and n is the order of the curve.
 */
// Each function below carries @Throws for the exceptions that its KDoc names. Without the
// annotation, such an exception ends a Swift program that calls the function.
public object P256 {
    /**
     * A private key of P-256: a number from 1 to n-1.
     *
     * [WeierstrassPrivateKey] has the public key, the export, ECDH and ECDSA.
     */
    public class PrivateKey private constructor(bytes: ByteArray) :
        WeierstrassPrivateKey<PublicKey, Signature>(Curve, bytes, PublicKey::fromBytes, Signature::fromCompact) {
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
     * A public key of P-256: a point of the curve other than the point at infinity.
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
     * An ECDSA signature of P-256.
     *
     * [EcdsaSignature] has the encodings and the recovery of the public key.
     */
    public class Signature private constructor(compact: ByteArray, recoveryId: Int?) :
        EcdsaSignature<PublicKey, Signature>(Curve, compact, recoveryId, PublicKey::fromBytes) {
        public companion object {
            /**
             * The signature that [bytes] hold in compact form: r and then s, 32 bytes each, with
             * the highest byte first. A JSON Web Token holds a signature in this form.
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
             * s. TLS and passkeys use this form.
             *
             * Only DER is valid. The function refuses a length that is not in its shortest form,
             * which BER allows. It also refuses an integer with a zero byte that it does not
             * need, an integer without a byte, a negative integer and bytes after the sequence.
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
}
