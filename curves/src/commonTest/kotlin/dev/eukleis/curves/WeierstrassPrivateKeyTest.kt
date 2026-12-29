package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The tests of the private keys, which every curve shares. A class for each curve extends this one. */
internal abstract class WeierstrassPrivateKeyTest<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>>(
    private val curve: CurveKeys<K, S>,
) {
    private fun privateKey(hex: String) = curve.privateKeyFromBytes(hex(hex))

    @Test
    fun theSmallestAndTheLargestKeyKeepTheirBytes() {
        for (key in listOf("1".padStart(64, '0'), curve.aroundOrder[0])) {
            assertEquals(key, bytesToHex(privateKey(key).toBytes()))
        }
    }

    // The messages are exact, so that none of them can hold bytes of a key.
    @Test
    fun numbersOutsideTheRangeAreRefused() {
        for (number in listOf("0".repeat(64), curve.aroundOrder[1], curve.aroundOrder[2], "f".repeat(64))) {
            val failure = assertFailsWith<IllegalArgumentException>(number) { privateKey(number) }
            assertEquals("the private key is not a number from 1 to n-1", failure.message)
        }
    }

    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> { curve.privateKeyFromBytes(ByteArray(size) { 1 }) }
            assertEquals("a private key has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = ByteArray(32) { 1 }
        val privateKey = curve.privateKeyFromBytes(bytes)
        bytes.fill(2)
        privateKey.toBytes().fill(3)

        assertEquals("01".repeat(32), bytesToHex(privateKey.toBytes()))
    }

    @Test
    fun publicKeysMatch() {
        curve.forEachKeyPair { privateKey, x, y ->
            val publicKey = curve.privateKeyFromBytes(privateKey).publicKey
            assertEquals("04$x$y", bytesToHex(publicKey.toBytes(compressed = false)))
        }
    }

    @Test
    fun theSharedSecretsOfWycheproofMatch() {
        curve.forEachEcdhCase(isValid = true) { privateKey, publicKey, shared ->
            val secret = curve.privateKeyFromBytes(privateKey).sharedSecret(curve.publicKeyFromBytes(publicKey))
            assertEquals(shared, bytesToHex(secret))
        }
    }

    @Test
    fun theInvalidPublicKeysOfWycheproofAreRefused() {
        curve.forEachEcdhCase(isValid = false) { _, publicKey, _ ->
            assertFailsWith<IllegalArgumentException> { curve.publicKeyFromBytes(publicKey) }
        }
    }

    @Test
    fun newKeysDiffer() {
        val keys = List(4) { bytesToHex(curve.generatePrivateKey().toBytes()) }
        assertEquals(4, keys.toSet().size)
    }

    @Test
    fun bothPartiesGetTheSameSecret() {
        val first = curve.generatePrivateKey()
        val second = curve.generatePrivateKey()

        assertEquals(
            bytesToHex(first.sharedSecret(second.publicKey)),
            bytesToHex(second.sharedSecret(first.publicKey)),
        )
    }

    // The compiler refuses such a call. An unchecked cast gets around it, and so does a raw type in Java.
    @Test
    fun aPublicKeyOfAnotherCurveGivesNoSharedSecret() {
        @Suppress("UNCHECKED_CAST")
        val otherCurvesPublicKey = curve.otherCurvesPublicKey() as K

        val failure = assertFailsWith<IllegalArgumentException> {
            curve.privateKeyFromBytes(privateKeyBytes).sharedSecret(otherCurvesPublicKey)
        }
        assertEquals("the public key is not a point of ${curve.name}", failure.message)
    }

    @Test
    fun theTextOfAKeyHoldsOnlyTheCurve() {
        curve.forEachKeyPair { privateKey, _, _ ->
            assertEquals("${curve.name} private key", curve.privateKeyFromBytes(privateKey).toString())
        }
    }

    @Test
    fun theSignaturesOfDigestsMatch() {
        curve.forEachCaseOf(ecdsaSignatures) { case ->
            val extraEntropy = case["extraEntropy"].ifEmpty { null }?.let(::hex)
            val signature = privateKey(case["d"]).signDigest(case.bytes("digest"), extraEntropy)

            assertEquals(case["r"] + case["s"], bytesToHex(signature.toCompact()))
            assertEquals(case.int("recoveryId"), signature.recoveryId)
        }
    }

    // Without extra entropy too, so that both functions have the same default.
    @Test
    fun aSignatureOfAMessageIsOneOfItsSha256Digest() {
        val privateKey = curve.privateKeyFromBytes(privateKeyBytes)
        val extraEntropy = ByteArray(32) { 0x11 }

        assertEquals(privateKey.signDigest(digest), privateKey.sign(message))
        assertEquals(privateKey.signDigest(digest, extraEntropy), privateKey.sign(message, extraEntropy))
        assertNotEquals(privateKey.sign(message), privateKey.sign(message, extraEntropy))
    }

    @Test
    fun aNewKeyVerifiesItsSignatures() {
        val privateKey = curve.generatePrivateKey()
        for (size in listOf(0, 1, 32, 1000)) {
            val message = ByteArray(size) { it.toByte() }
            assertEquals(true, privateKey.publicKey.verify(privateKey.sign(message), message), "$size bytes")
        }
    }

    @Test
    fun otherLengthsOfADigestAndOfExtraEntropyAreRefused() {
        val privateKey = curve.privateKeyFromBytes(privateKeyBytes)
        for (size in listOf(0, 20, 31, 33, 64)) {
            val bytes = ByteArray(size)
            val ofDigest = assertFailsWith<IllegalArgumentException> { privateKey.signDigest(bytes) }
            assertEquals("a digest has 32 bytes, not $size", ofDigest.message)

            for (sign in listOf({ privateKey.signDigest(digest, bytes) }, { privateKey.sign(message, bytes) })) {
                val ofExtraEntropy = assertFailsWith<IllegalArgumentException> { sign() }
                assertEquals("the extra entropy has 32 bytes, not $size", ofExtraEntropy.message)
            }
        }
    }

    // Signing overwrites its secrets, and none of these arrays is its own.
    @Test
    fun signingChangesNoArrayOfTheCallerAndNoKey() {
        val privateKey = curve.privateKeyFromBytes(privateKeyBytes)
        val message = ByteArray(32) { 1 }
        val extraEntropy = ByteArray(32) { 2 }
        val first = privateKey.signDigest(message, extraEntropy)
        privateKey.sign(message, extraEntropy)

        assertEquals("01".repeat(32), bytesToHex(message))
        assertEquals("02".repeat(32), bytesToHex(extraEntropy))
        assertEquals(bytesToHex(privateKeyBytes), bytesToHex(privateKey.toBytes()))
        assertEquals(first, privateKey.signDigest(message, extraEntropy))
    }
}
