package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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

    // Dummy tests: signing has no code yet. Each one calls a stub as a user of the library would,
    // and expects the error of a stub.

    @Test
    fun signIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> { curve.privateKeyFromBytes(privateKeyBytes).sign(message) }
    }

    @Test
    fun signDigestIsNotImplementedYet() {
        val extraEntropy = ByteArray(32) { 0x11 }

        assertFailsWith<NotImplementedError> {
            curve.privateKeyFromBytes(privateKeyBytes).signDigest(digest, extraEntropy)
        }
    }
}
