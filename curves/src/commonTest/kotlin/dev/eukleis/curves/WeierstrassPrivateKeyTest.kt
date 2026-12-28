package dev.eukleis.curves

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of WeierstrassPrivateKey.kt as a user of the library would,
// and expects the error of a stub.
//
// The class has no public constructor, so the tests reach its functions through secp256k1, the
// one curve that Eukleis has. The functions of Secp256k1 that make the objects are stubs too. A
// test fails once its function and the functions that the test calls before it have their code:
// replace the test then with tests of what the function does. Secp256k1Test.kt has the inputs.
class WeierstrassPrivateKeyTest {
    @Test
    fun publicKeyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).publicKey }
    }

    @Test
    fun toBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).toBytes() }
    }

    @Test
    fun sharedSecretIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PrivateKey.fromBytes(privateKeyBytes)
                .sharedSecret(Secp256k1.PublicKey.fromBytes(otherPublicKeyBytes))
        }
    }

    @Test
    fun signIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).sign(message) }
    }

    @Test
    fun signDigestIsNotImplementedYet() {
        val extraEntropy = ByteArray(32) { 0x11 }

        assertFailsWith<NotImplementedError> {
            Secp256k1.PrivateKey.fromBytes(privateKeyBytes).signDigest(digest, extraEntropy)
        }
    }

    @Test
    fun toStringIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).toString() }
    }

    /** Signs and verifies with the classes that all short Weierstrass curves share, and names no curve. */
    private fun <K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> signsAndVerifies(
        privateKey: WeierstrassPrivateKey<K, S>,
        message: ByteArray,
    ): Boolean = privateKey.publicKey.verify(privateKey.sign(message), message)

    @Test
    fun codeForEveryCurveIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            signsAndVerifies(Secp256k1.PrivateKey.fromBytes(privateKeyBytes), message)
        }
    }
}
