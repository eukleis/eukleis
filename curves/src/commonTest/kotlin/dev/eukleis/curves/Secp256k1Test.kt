package dev.eukleis.curves

import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertFailsWith

// Valid inputs for the dummy tests of this module. With them, a test of one stub still reaches
// that stub when the stubs before it in the same call have their code.

/** The private key 1. */
internal val privateKeyBytes: ByteArray = hex("0000000000000000000000000000000000000000000000000000000000000001")

/** The public key of the private key 1, which is the base point G, in compressed form. */
internal val publicKeyBytes: ByteArray = hex("0279be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798")

/** The public key of the private key 2, in compressed form. */
internal val otherPublicKeyBytes: ByteArray = hex("02c6047f9441ed7d6d3045406e95c07cd85c778e4b8cef3ca7abac09b95c709ee5")

/** The x-coordinate of the base point G. */
internal val xOnlyPublicKeyBytes: ByteArray = hex("79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798")

/** r = 1 and s = 1 in compact form. No test needs a signature that verifies. */
internal val compactSignatureBytes: ByteArray = hex(
    """
    0000000000000000000000000000000000000000000000000000000000000001
    0000000000000000000000000000000000000000000000000000000000000001
    """,
)

/** r = 1 and s = 1 in DER. */
internal val derSignatureBytes: ByteArray = hex("3006020101020101")

internal val message: ByteArray = "abc".encodeToByteArray()

/** The SHA-256 digest of "abc", from FIPS 180-2, appendix B.1. */
internal val digest: ByteArray = hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")

// Dummy tests. Each one calls one stub of Secp256k1.kt as a user of the library would, and expects
// the error of a stub. A test fails once its function has its code, and so do the functions that
// the test calls before it: replace the test then with tests of what the function does.
class Secp256k1Test {
    @Test
    fun privateKeyGenerateIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.generate() }
    }

    @Test
    fun privateKeyFromBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes) }
    }

    @Test
    fun privateKeyXOnlyPublicKeyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).xOnlyPublicKey }
    }

    @Test
    fun privateKeySignSchnorrIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.PrivateKey.fromBytes(privateKeyBytes).signSchnorr(message)
        }
    }

    @Test
    fun privateKeySignSchnorrWithAuxRandIsNotImplementedYet() {
        val auxRand = ByteArray(32)

        assertFailsWith<NotImplementedError> {
            Secp256k1.PrivateKey.fromBytes(privateKeyBytes).signSchnorr(message, auxRand)
        }
    }

    @Test
    fun publicKeyFromBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.PublicKey.fromBytes(publicKeyBytes) }
    }

    @Test
    fun signatureFromCompactIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromCompact(compactSignatureBytes, recoveryId = 0) }
    }

    @Test
    fun signatureFromDerIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.Signature.fromDer(derSignatureBytes) }
    }

    @Test
    fun xOnlyPublicKeyFromBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes) }
    }

    @Test
    fun xOnlyPublicKeyToBytesIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes).toBytes() }
    }

    @Test
    fun xOnlyPublicKeyVerifyIsNotImplementedYet() {
        // 64 bytes, as a signature of BIP-340 has. No test needs a signature that verifies.
        val signature = ByteArray(64)

        assertFailsWith<NotImplementedError> {
            Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes).verify(signature, message)
        }
    }

    @Test
    fun xOnlyPublicKeyEqualsIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes)
                .equals(Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes))
        }
    }

    @Test
    fun xOnlyPublicKeyHashCodeIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes).hashCode() }
    }

    @Test
    fun xOnlyPublicKeyToStringIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes).toString() }
    }
}
