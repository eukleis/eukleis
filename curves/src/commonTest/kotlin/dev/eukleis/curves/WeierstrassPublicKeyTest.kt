package dev.eukleis.curves

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of WeierstrassPublicKey.kt as a user of the library would,
// and expects the error of a stub.
//
// The class has no public constructor, so the tests reach its functions through secp256k1, the
// one curve that Eukleis has. The functions of Secp256k1 that make the objects are stubs too. A
// test fails once its function and the functions that the test calls before it have their code:
// replace the test then with tests of what the function does. Secp256k1Test.kt has the inputs.
class WeierstrassPublicKeyTest {
    @Test
    fun toBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes).toBytes(compressed = false)
        }
    }

    @Test
    fun verifyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes)
                .verify(Secp256k1.Signature.fromCompact(compactSignatureBytes), message)
        }
    }

    @Test
    fun verifyWithRequireLowSIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes)
                .verify(Secp256k1.Signature.fromCompact(compactSignatureBytes), message, requireLowS = false)
        }
    }

    @Test
    fun verifyDigestIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes)
                .verifyDigest(Secp256k1.Signature.fromDer(derSignatureBytes), digest)
        }
    }

    @Test
    fun verifyDigestWithRequireLowSIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes)
                .verifyDigest(Secp256k1.Signature.fromDer(derSignatureBytes), digest, requireLowS = false)
        }
    }

    @Test
    fun equalsIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PublicKey.fromBytes(publicKeyBytes).equals(Secp256k1.PublicKey.fromBytes(otherPublicKeyBytes))
        }
    }

    @Test
    fun hashCodeIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PublicKey.fromBytes(publicKeyBytes).hashCode() }
    }

    @Test
    fun toStringIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PublicKey.fromBytes(publicKeyBytes).toString() }
    }
}
