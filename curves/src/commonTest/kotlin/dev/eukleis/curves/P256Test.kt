package dev.eukleis.curves

import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** The public key of the private key 1 of P-256, which is its base point G, in compressed form. */
private val p256PublicKeyBytes: ByteArray = hex("036b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296")

// Dummy tests. Each one calls one stub of P256.kt as a user of the library would, and expects the
// error of a stub. A test fails once its function has its code: replace the test then with tests
// of what the function does. Secp256k1Test.kt has the inputs that are valid on both curves.
class P256Test {
    @Test
    fun privateKeyGenerateIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.PrivateKey.generate() }
    }

    @Test
    fun privateKeyFromBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.PrivateKey.fromBytes(privateKeyBytes) }
    }

    @Test
    fun publicKeyFromBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.PublicKey.fromBytes(p256PublicKeyBytes) }
    }

    @Test
    fun signatureFromCompactIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.Signature.fromCompact(compactSignatureBytes, recoveryId = 0) }
    }

    @Test
    fun signatureFromDerIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.Signature.fromDer(derSignatureBytes) }
    }
}
