package dev.eukleis.curves

import kotlin.test.Test
import kotlin.test.assertFailsWith

// Dummy tests. Each one calls one stub of EcdsaSignature.kt as a user of the library would, and
// expects the error of a stub.
//
// The class has no public constructor, so the tests reach its functions through secp256k1, the
// one curve that Eukleis has. The functions of Secp256k1 that make the objects are stubs too. A
// test fails once its function and the functions that the test calls before it have their code:
// replace the test then with tests of what the function does. Secp256k1Test.kt has the inputs.
class EcdsaSignatureTest {
    @Test
    fun recoveryIdIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.Signature.fromCompact(compactSignatureBytes, recoveryId = 1).recoveryId
        }
    }

    @Test
    fun isLowSIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromCompact(compactSignatureBytes).isLowS }
    }

    @Test
    fun toCompactIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromDer(derSignatureBytes).toCompact() }
    }

    @Test
    fun toDerIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromCompact(compactSignatureBytes).toDer() }
    }

    @Test
    fun recoverPublicKeyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.Signature.fromCompact(compactSignatureBytes, recoveryId = 0).recoverPublicKey(message)
        }
    }

    @Test
    fun recoverPublicKeyFromDigestIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.Signature.fromCompact(compactSignatureBytes, recoveryId = 0).recoverPublicKeyFromDigest(digest)
        }
    }

    @Test
    fun equalsIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.Signature.fromCompact(compactSignatureBytes)
                .equals(Secp256k1.Signature.fromDer(derSignatureBytes))
        }
    }

    @Test
    fun hashCodeIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromCompact(compactSignatureBytes).hashCode() }
    }

    @Test
    fun toStringIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromCompact(compactSignatureBytes).toString() }
    }
}
