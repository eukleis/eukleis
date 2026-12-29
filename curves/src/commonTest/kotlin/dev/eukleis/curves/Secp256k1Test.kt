package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Valid inputs for the dummy tests of this module. With them, a test of one stub still reaches
// that stub when the stubs before it in the same call have their code.

/** The private key 1. */
internal val privateKeyBytes: ByteArray = hex("0000000000000000000000000000000000000000000000000000000000000001")

/** The x-coordinate of the base point G. */
internal val xOnlyPublicKeyBytes: ByteArray = hex("79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798")

internal val message: ByteArray = "abc".encodeToByteArray()

/** The SHA-256 digest of "abc", from FIPS 180-2, appendix B.1. */
internal val digest: ByteArray = hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")

internal class Secp256k1PrivateKeyTest :
    WeierstrassPrivateKeyTest<Secp256k1.PublicKey, Secp256k1.Signature>(secp256k1Keys) {
    @Test
    fun theSignaturesOfTinySecp256k1Match() {
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "valid" }) { case ->
            val signature = Secp256k1.PrivateKey.fromBytes(case.bytes("d")).signDigest(case.bytes("m"))
            assertEquals(case["signature"], bytesToHex(signature.toCompact()))
            assertEquals(case.int("recoveryId"), signature.recoveryId)
        }
    }

    // m is the SHA-256 digest of these descriptions. The other ones say only "Strange hash".
    @Test
    fun theSignaturesOfTinySecp256k1sMessagesMatch() {
        tinySecp256k1Ecdsa.forEachCase({
            it["list"] == "valid" && "description" in it && "ange hash" !in it["description"]
        }) { case ->
            val privateKey = Secp256k1.PrivateKey.fromBytes(case.bytes("d"))
            val signature = privateKey.sign(case["description"].encodeToByteArray())
            assertEquals(case["signature"], bytesToHex(signature.toCompact()))
        }
    }

    // The file leaves out the extra entropy. These values are in tests/ecdsa.js of tiny-secp256k1.
    @Test
    fun theSignaturesOfTinySecp256k1WithExtraEntropyMatch() {
        val extraEntropies = mapOf(
            "0" to "0".repeat(64),
            "1" to "1".padStart(64, '0'),
            "Rand" to "6e723d3fd94ed5d2b6bdd4f123364b0f3ca52af829988a63f8afe91d29db1c33",
            "N" to secp256k1Keys.aroundOrder[1],
            "Max" to "f".repeat(64),
        )
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "extraEntropy" }) { case ->
            val privateKey = Secp256k1.PrivateKey.fromBytes(case.bytes("d"))
            val plain = privateKey.signDigest(case.bytes("m"))
            assertEquals(case["signature"], bytesToHex(plain.toCompact()))
            assertEquals(case.int("recoveryId"), plain.recoveryId)
            for ((name, extraEntropy) in extraEntropies) {
                val signature = privateKey.signDigest(case.bytes("m"), hex(extraEntropy))
                assertEquals(case["extraEntropy$name"], bytesToHex(signature.toCompact()), name)
                assertEquals(case.int("recoveryId$name"), signature.recoveryId, name)
            }
        }
    }

    // The key 0, and keys of n or more
    @Test
    fun theInvalidPrivateKeysOfTinySecp256k1AreRefused() {
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "invalid.sign" }) { case ->
            assertFailsWith<IllegalArgumentException> { Secp256k1.PrivateKey.fromBytes(case.bytes("d")) }
        }
    }
}

internal class Secp256k1PublicKeyTest :
    WeierstrassPublicKeyTest<Secp256k1.PublicKey, Secp256k1.Signature>(secp256k1Keys) {
    // In this file, a signature with a high s is not valid.
    @Test
    fun theBitcoinSignaturesOfWycheproofGetTheirResults() {
        secp256k1EcdsaBitcoinWycheproof.forEachCase { case ->
            val publicKey = Secp256k1.PublicKey.fromBytes(case.bytes("publicKey.uncompressed"))
            val isValid = signatureOrNull { Secp256k1.Signature.fromDer(case.bytes("sig")) }
                ?.let { publicKey.verify(it, case.bytes("msg")) }
            assertEquals(case["result"] == "valid", isValid ?: false)
        }
    }

    // A bad key, a number of the signature outside its range, or a high s
    @Test
    fun theInvalidSignaturesOfTinySecp256k1AreRefused() {
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "invalid.verify" }) { case ->
            val publicKey = signatureOrNull { Secp256k1.PublicKey.fromBytes(case.bytes("Q")) }
            val signature = signatureOrNull { Secp256k1.Signature.fromCompact(case.bytes("signature")) }
            val isValid = publicKey != null && signature != null && publicKey.verifyDigest(signature, case.bytes("m"))
            assertEquals(false, isValid)
        }
    }
}

internal class Secp256k1SignatureTest : EcdsaSignatureTest<Secp256k1.PublicKey, Secp256k1.Signature>(secp256k1Keys) {
    // Only the cases with a description, because all of them take many seconds on JS.
    @Test
    fun recoveryGivesTheKeysOfTinySecp256k1() {
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "valid" && "description" in it }) { case ->
            val signature = Secp256k1.Signature.fromCompact(case.bytes("signature"), case.int("recoveryId"))
            val publicKey = Secp256k1.PrivateKey.fromBytes(case.bytes("d")).publicKey
            assertEquals(publicKey, signature.recoverPublicKeyFromDigest(case.bytes("m")))
        }
    }

    // r or s outside its range, an r that is no x-coordinate, and a digest of 33 bytes
    @Test
    fun theInvalidRecoveriesOfTinySecp256k1AreRefused() {
        tinySecp256k1Ecdsa.forEachCase({ it["list"] == "invalid.recover" }) { case ->
            val recoveryIds = if ("recoveryId" in case) listOf(case.int("recoveryId")) else listOf(0, 1, 2, 3)
            for (recoveryId in recoveryIds) {
                assertFailsWith<IllegalArgumentException>("recovery id $recoveryId") {
                    Secp256k1.Signature.fromCompact(case.bytes("signature"), recoveryId)
                        .recoverPublicKeyFromDigest(case.bytes("m"))
                }
            }
        }
    }
}

// Dummy tests. Each one calls one stub of Secp256k1.kt as a user of the library would, and expects
// the error of a stub. A test fails once its function has its code, and so do the functions that
// the test calls before it: replace the test then with tests of what the function does.
class Secp256k1Test {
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
