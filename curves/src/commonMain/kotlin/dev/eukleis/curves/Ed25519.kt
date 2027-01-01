package dev.eukleis.curves

import dev.eukleis.core.randomBytes
import dev.eukleis.curves.curve25519.Edwards25519
import kotlin.jvm.JvmStatic

/**
 * Ed25519, the signatures of RFC 8032 on the curve edwards25519. SSH, TLS 1.3 and Solana use it.
 *
 * ```
 * val privateKey = Ed25519.PrivateKey.generate()
 * val signature = privateKey.sign(message)
 * val valid = privateKey.publicKey.verify(signature, message)
 * ```
 */
// Each function below carries @Throws for the exceptions that its KDoc names. Without the
// annotation, such an exception ends a Swift program that calls the function.
public object Ed25519 {
    /**
     * A private key of Ed25519: any 32 bytes.
     *
     * [EdwardsPrivateKey] has the public key, the export and the signatures.
     */
    public class PrivateKey private constructor(bytes: ByteArray) :
        EdwardsPrivateKey<PublicKey>(Edwards25519, bytes, PublicKey::fromBytes) {
        public companion object {
            /**
             * A new private key: 32 bytes from `randomBytes` of `eukleis-core`.
             *
             * @throws IllegalStateException when the platform has no secure random source
             */
            @JvmStatic
            @Throws(IllegalStateException::class)
            public fun generate(): PrivateKey = PrivateKey(randomBytes(32))

            /**
             * The private key that [bytes] hold. Some libraries write 64 bytes, which are the private
             * key and then the public key. Pass only the first 32 of them.
             *
             * @throws IllegalArgumentException when [bytes] do not have 32 bytes. The message of
             * the exception holds none of the bytes.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PrivateKey = PrivateKey(copyOfPrivateKey(bytes))
        }
    }

    /**
     * A public key of Ed25519: a point of the curve edwards25519.
     *
     * [EdwardsPublicKey] has the encoding and the verification.
     */
    public class PublicKey private constructor(bytes: ByteArray) : EdwardsPublicKey(Edwards25519, bytes) {
        public companion object {
            /**
             * The public key that [bytes] hold, in the encoding of RFC 8032: 32 bytes with the
             * y-coordinate, the lowest byte first, and one bit of the x-coordinate.
             *
             * As ZIP 215 asks, the function also accepts a y-coordinate of p = 2^255 - 19 or more,
             * which stands for its remainder mod p, and a bit of 1 for the x-coordinate 0. It accepts
             * points of small order too. [EdwardsPublicKey.verifyStrict] refuses every signature for
             * such keys.
             *
             * @throws IllegalArgumentException when [bytes] have another length, or when the curve has
             * no point with this y-coordinate
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PublicKey = PublicKey(bytes)
        }
    }
}
