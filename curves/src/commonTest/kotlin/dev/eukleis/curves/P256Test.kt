package dev.eukleis.curves

import kotlin.test.Test
import kotlin.test.assertFailsWith

internal class P256PrivateKeyTest : WeierstrassPrivateKeyTest<P256.PublicKey, P256.Signature>(p256Keys)

internal class P256PublicKeyTest : WeierstrassPublicKeyTest<P256.PublicKey, P256.Signature>(p256Keys)

// Dummy tests. Each one calls one stub of P256.kt as a user of the library would, and expects the
// error of a stub. A test fails once its function has its code: replace the test then with tests
// of what the function does. Secp256k1Test.kt has the inputs that are valid on both curves.
class P256Test {
    @Test
    fun signatureFromCompactIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.Signature.fromCompact(compactSignatureBytes, recoveryId = 0) }
    }

    @Test
    fun signatureFromDerIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { P256.Signature.fromDer(derSignatureBytes) }
    }
}
