package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

// Valid inputs for the tests of this module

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

    // The points of these private keys have an even y and an odd one. The key is the same x for
    // both, so two private keys have one x-only public key.
    @Test
    fun xOnlyPublicKeysMatch() {
        secp256k1Keys.forEachKeyPair { privateKey, x, _ ->
            assertEquals(x, bytesToHex(Secp256k1.PrivateKey.fromBytes(privateKey).xOnlyPublicKey.toBytes()))
        }
        val largest = Secp256k1.PrivateKey.fromBytes(hex(secp256k1Keys.aroundOrder[0]))
        assertEquals(Secp256k1.PrivateKey.fromBytes(privateKeyBytes).xOnlyPublicKey, largest.xOnlyPublicKey)
    }

    @Test
    fun theSchnorrSignaturesOfBip340Match() {
        bip340.forEachCase({ it["secret key"].isNotEmpty() }) { case ->
            val privateKey = Secp256k1.PrivateKey.fromBytes(case.bytes("secret key"))
            assertEquals(case["public key"].lowercase(), bytesToHex(privateKey.xOnlyPublicKey.toBytes()))
            val signature = privateKey.signSchnorr(case.bytes("message"), case.bytes("aux_rand"))
            assertEquals(case["signature"].lowercase(), bytesToHex(signature))
        }
    }

    // Private keys whose points have an even and an odd y, nonces with both too, auxiliary bytes
    // with all bits 0 and all bits 1, and messages around the ends of the blocks of SHA-256
    @Test
    fun theSchnorrSignaturesMatch() {
        schnorrSignatures.forEachCase { case ->
            val signature = Secp256k1.PrivateKey.fromBytes(case.bytes("d"))
                .signSchnorr(case.bytes("message"), case.bytes("auxRand"))
            assertEquals(case["signature"], bytesToHex(signature))
        }
    }

    @Test
    fun eachSchnorrSignatureGetsNewRandomBytes() {
        val privateKey = Secp256k1.PrivateKey.generate()
        val signatures = List(4) { privateKey.signSchnorr(message) }
        for (signature in signatures) assertEquals(true, privateKey.xOnlyPublicKey.verify(signature, message))
        // r is x of the point of the nonce, so the nonces differ too.
        assertEquals(4, signatures.map { bytesToHex(it.copyOf(32)) }.toSet().size)
    }

    @Test
    fun otherLengthsOfTheAuxiliaryBytesAreRefused() {
        val privateKey = Secp256k1.PrivateKey.fromBytes(privateKeyBytes)
        for (size in listOf(0, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> { privateKey.signSchnorr(message, ByteArray(size)) }
            assertEquals("the auxiliary random data has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun signingWithSchnorrChangesNoArrayOfTheCallerAndNoKey() {
        val case = schnorrSignatures.cases.first()
        val privateKey = Secp256k1.PrivateKey.fromBytes(case.bytes("d"))
        val message = case.bytes("message")
        val auxRand = case.bytes("auxRand")
        repeat(2) { assertEquals(case["signature"], bytesToHex(privateKey.signSchnorr(message, auxRand))) }

        assertEquals(case["message"], bytesToHex(message))
        assertEquals(case["auxRand"], bytesToHex(auxRand))
        assertEquals(case["d"], bytesToHex(privateKey.toBytes()))
        assertEquals(case["publicKey"], bytesToHex(privateKey.xOnlyPublicKey.toBytes()))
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

internal class Secp256k1XOnlyPublicKeyTest {
    private fun publicKey(hex: String) = Secp256k1.XOnlyPublicKey.fromBytes(hex(hex))

    private fun assertRefused(message: String, encoding: String) {
        val failure = assertFailsWith<IllegalArgumentException>(encoding) { publicKey(encoding) }
        assertEquals(message, failure.message, encoding)
    }

    @Test
    fun theXOfAPointIsReadAndWritten() {
        secp256k1Keys.forEachPoint { x, _ -> assertEquals(x, bytesToHex(publicKey(x).toBytes())) }
    }

    @Test
    fun otherLengthsAreRefused() {
        val x = bytesToHex(xOnlyPublicKeyBytes)
        assertRefused("an x-only public key has 32 bytes, not 0", "")
        assertRefused("an x-only public key has 32 bytes, not 31", x.drop(2))
        // The compressed form of the same point.
        assertRefused("an x-only public key has 32 bytes, not 33", "02$x")
        assertRefused("an x-only public key has 32 bytes, not 64", x + x)
    }

    @Test
    fun numbersThatAreNoXAreRefused() {
        assertRefused("x of the public key is p or more", secp256k1Keys.smallXPlusP)
        assertRefused("x of the public key is p or more", "f".repeat(64))
        assertRefused("no point of secp256k1 has the x of the public key", secp256k1Keys.xOfNoPoint)
        assertRefused("no point of secp256k1 has the x of the public key", "0".repeat(64))
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = xOnlyPublicKeyBytes.copyOf()
        val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(bytes)
        bytes.fill(0)
        publicKey.toBytes().fill(0)
        assertEquals(bytesToHex(xOnlyPublicKeyBytes), bytesToHex(publicKey.toBytes()))
    }

    @Test
    fun keysAreEqualWhenTheyHaveTheSameX() {
        val x = bytesToHex(xOnlyPublicKeyBytes)
        val publicKey = publicKey(x)
        assertEquals(publicKey, publicKey(x))
        assertEquals(publicKey.hashCode(), publicKey(x).hashCode())
        assertNotEquals(publicKey, publicKey(secp256k1Keys.pointWithSmallX.first))
        // The key of ECDSA for the same point is another kind of key.
        assertNotEquals<Any>(publicKey, Secp256k1.PublicKey.fromBytes(hex("02$x")))
    }

    @Test
    fun theTextOfAKeyHoldsTheCurveAndTheBytes() {
        assertEquals(
            "secp256k1 x-only public key 79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798",
            Secp256k1.XOnlyPublicKey.fromBytes(xOnlyPublicKeyBytes).toString(),
        )
    }

    // Two of the keys are no x of a point. A signature by such a key counts as not valid.
    @Test
    fun theSignaturesOfBip340GetTheirResults() {
        bip340.forEachCase { case ->
            val isValid = signatureOrNull { Secp256k1.XOnlyPublicKey.fromBytes(case.bytes("public key")) }
                ?.verify(case.bytes("signature"), case.bytes("message"))
            assertEquals(case["verification result"] == "TRUE", isValid ?: false)
        }
    }

    @Test
    fun aSignatureIsOfOneMessageAndOneKey() {
        val otherKey = publicKey(secp256k1Keys.pointWithSmallX.first)
        schnorrSignatures.forEachCase { case ->
            val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(case.bytes("publicKey"))
            val signature = case.bytes("signature")
            val message = case.bytes("message")
            assertEquals(true, publicKey.verify(signature, message))
            assertEquals(false, publicKey.verify(signature, message + 0), "a longer message")
            assertEquals(false, otherKey.verify(signature, message), "another key")
            assertEquals(case["signature"], bytesToHex(signature))
            assertEquals(case["message"], bytesToHex(message))
        }
    }

    @Test
    fun aSignatureWithAnotherBitIsNotValid() {
        val case = schnorrSignatures.cases.first()
        val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(case.bytes("publicKey"))
        for (index in 0 until 64) {
            val signature = case.bytes("signature")
            signature[index] = (signature[index].toInt() xor (1 shl index % 8)).toByte()
            assertEquals(false, publicKey.verify(signature, case.bytes("message")), "byte $index")
        }
    }

    // The first 64 bytes of the longer ones are a valid signature.
    @Test
    fun aSignatureOfAnotherLengthIsNotValid() {
        val case = schnorrSignatures.cases.first()
        val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(case.bytes("publicKey"))
        for (size in listOf(0, 1, 32, 63, 65, 96, 128)) {
            val signature = case.bytes("signature").copyOf(size)
            assertEquals(false, publicKey.verify(signature, case.bytes("message")), "$size bytes")
        }
    }
}
