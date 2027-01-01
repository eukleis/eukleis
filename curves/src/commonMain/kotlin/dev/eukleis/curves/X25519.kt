package dev.eukleis.curves

import dev.eukleis.core.randomBytes
import dev.eukleis.curves.curve25519.Curve25519
import kotlin.jvm.JvmStatic

/**
 * X25519, the key exchange of RFC 7748 on Curve25519. TLS 1.3, SSH, Signal and WireGuard use it.
 *
 * ```
 * val privateKey = X25519.PrivateKey.generate()
 * val sharedSecret = privateKey.sharedSecret(peerPublicKey)
 * ```
 */
// Each function below carries @Throws for the exceptions that its KDoc names. Without the
// annotation, such an exception ends a Swift program that calls the function.
public object X25519 {
    /**
     * A private key of X25519: any 32 bytes.
     *
     * X25519 ignores the lowest three bits of the first byte and the highest bit of the last one,
     * and it takes the bit below that one for 1. So two private keys that differ only in these five
     * bits have the same public key.
     *
     * [MontgomeryPrivateKey] has the public key, the export and the key exchange.
     */
    public class PrivateKey private constructor(bytes: ByteArray) :
        MontgomeryPrivateKey<PublicKey>(Curve25519, bytes, PublicKey::fromBytes) {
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
             * The private key that [bytes] hold.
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
     * A public key of X25519: the u-coordinate of a point of Curve25519 or of its twist, except
     * the few that give every private key the same shared secret.
     *
     * [MontgomeryPublicKey] has the encoding.
     */
    public class PublicKey private constructor(bytes: ByteArray) : MontgomeryPublicKey(Curve25519, bytes) {
        public companion object {
            /**
             * The public key that [bytes] hold: 32 bytes, with the lowest first.
             *
             * As RFC 7748 asks, the function ignores the highest bit of the last byte, and accepts
             * a number of p = 2^255 - 19 or more, which stands for its remainder mod p.
             *
             * @throws IllegalArgumentException when [bytes] have another length, or hold a point of
             * low order. There are five such numbers mod p, 0 and 1 among them. With each of them,
             * the shared secret would be 0 for every private key.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PublicKey = PublicKey(bytes)
        }
    }
}
