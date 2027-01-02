package dev.eukleis.pq

import dev.eukleis.core.randomBytes
import dev.eukleis.pq.mlkem.EncapsulationKey
import dev.eukleis.pq.mlkem.ParameterSet
import kotlin.jvm.JvmStatic

/**
 * ML-KEM-1024, the parameter set of FIPS 203 with the largest keys and ciphertexts. It is in security
 * category 5, that of AES-256. NIST recommends [MlKem768] as the default.
 *
 * ML-KEM gives two parties the same 32 secret bytes. No known attack computes them from the bytes that
 * the parties send, not even with a quantum computer:
 *
 * ```
 * // Alice, who sends the bytes of privateKey.publicKey to Bob
 * val privateKey = MlKem1024.PrivateKey.generate()
 * // Bob, who sends encapsulation.ciphertext back and keeps encapsulation.sharedSecret
 * val encapsulation = MlKem1024.PublicKey.fromBytes(received).encapsulate()
 * // Alice
 * val sharedSecret = privateKey.decapsulate(ciphertext)
 * ```
 */
// Each function below carries @Throws for the exceptions that its KDoc names. Without the
// annotation, such an exception ends a Swift program that calls the function.
public object MlKem1024 {
    /**
     * A private key of ML-KEM-1024, made from a seed of 64 bytes.
     *
     * [MlKemPrivateKey] has the public key, the export and the decapsulation.
     */
    public class PrivateKey private constructor(seed: ByteArray) :
        MlKemPrivateKey<PublicKey>(ParameterSet.ML_KEM_1024, seed, ::PublicKey) {
        public companion object {
            /**
             * A new private key, whose seed is 64 bytes from `randomBytes` of `eukleis-core`.
             *
             * @throws IllegalStateException when the platform has no secure random source
             */
            @JvmStatic
            @Throws(IllegalStateException::class)
            public fun generate(): PrivateKey = PrivateKey(randomBytes(PRIVATE_KEY_SEED_SIZE))

            /**
             * The private key for the 64 bytes of [seed]: the seeds d and z of FIPS 203, in this order.
             * Any 64 bytes are a seed.
             *
             * Some libraries write the expanded key of FIPS 203 instead, which has more bytes. Eukleis
             * does not read it, and nobody can compute the seed from it.
             *
             * @throws IllegalArgumentException when [seed] does not have 64 bytes. The message of the
             * exception holds none of the bytes.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromSeed(seed: ByteArray): PrivateKey = PrivateKey(copyOfSeed(ParameterSet.ML_KEM_1024, seed))
        }
    }

    /**
     * A public key of ML-KEM-1024.
     *
     * [MlKemPublicKey] has the encoding and the encapsulation.
     */
    public class PublicKey internal constructor(key: EncapsulationKey) : MlKemPublicKey(key) {
        public companion object {
            /**
             * The public key that [bytes] hold, in the encoding of FIPS 203: 1568 bytes.
             *
             * @throws IllegalArgumentException when [bytes] have another length, or hold a number of
             * 3329 or more. These are the two checks that FIPS 203 asks for.
             */
            @JvmStatic
            @Throws(IllegalArgumentException::class)
            public fun fromBytes(bytes: ByteArray): PublicKey = PublicKey(EncapsulationKey(ParameterSet.ML_KEM_1024, bytes))
        }
    }
}
