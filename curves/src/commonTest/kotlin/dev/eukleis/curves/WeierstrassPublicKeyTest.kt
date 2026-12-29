package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/** The tests of the public keys, which every curve shares. A class for each curve extends this one. */
internal abstract class WeierstrassPublicKeyTest<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>>(
    private val curve: CurveKeys<K, S>,
) {
    private fun publicKey(hex: String): K = curve.publicKeyFromBytes(hex(hex))

    private fun assertRefused(message: String, encoding: String) {
        val failure = assertFailsWith<IllegalArgumentException>(encoding) { publicKey(encoding) }
        assertEquals(message, failure.message, encoding)
    }

    /** 02 for an even y, and 03 for an odd one. */
    private fun prefixOf(y: String): String = if (y.last().digitToInt(16) % 2 == 0) "02" else "03"

    @Test
    fun bothFormsOfAPointAreReadAndWritten() {
        curve.forEachPoint { x, y ->
            val compressed = prefixOf(y) + x
            val uncompressed = "04$x$y"
            for (encoding in listOf(compressed, uncompressed)) {
                val publicKey = publicKey(encoding)
                assertEquals(compressed, bytesToHex(publicKey.toBytes()))
                assertEquals(uncompressed, bytesToHex(publicKey.toBytes(compressed = false)))
            }
        }
    }

    @Test
    fun otherLengthsAreRefused() {
        // 00 alone is the encoding of the point at infinity.
        for (size in listOf(0, 1, 32, 34, 64, 66)) {
            assertRefused("a public key has 33 or 65 bytes, not $size", "00".repeat(size))
        }
    }

    // Everything after the first byte is right, so the first byte alone is the reason.
    @Test
    fun otherFirstBytesAreRefused() {
        val (x, y) = curve.pointWithSmallX
        // 05 and x is the compact form, which SEC 1 does not have. It does not tell which y is
        // meant. In Rust, the k256 crate takes the even one and the p256 crate the smaller one, so
        // about half of all keys become another key.
        for (first in listOf("00", "01", "04", "05", "06", "07", "82", "ff")) {
            assertRefused("a public key of 33 bytes starts with 02 or 03, not $first", first + x)
        }
        // 06 and 07 are the hybrid forms of a point with an even and an odd y.
        for (first in listOf("00", "02", "03", "05", "06", "07", "84", "ff")) {
            assertRefused("a public key of 65 bytes starts with 04, not $first", first + x + y)
        }
    }

    // Each of these is the encoding of a point of the curve when its large coordinate is taken mod p.
    @Test
    fun coordinatesOfPOrMoreAreRefused() {
        val (_, y) = curve.pointWithSmallX
        assertRefused("x of the public key is p or more", "02${curve.smallXPlusP}")
        assertRefused("x of the public key is p or more", "04${curve.smallXPlusP}$y")

        val (x, _) = curve.pointWithSmallY
        assertRefused("y of the public key is p or more", "04$x${curve.smallYPlusP}")
    }

    @Test
    fun coordinatesOfNoPointAreRefused() {
        val message = "the public key is not a point of ${curve.name}"
        val (x, y) = curve.pointWithSmallX
        val (otherX, _) = curve.pointWithSmallY
        assertRefused(message, "04$otherX$y")
        assertRefused(message, "04$x${"0".repeat(64)}")
        assertRefused(message, "04${"0".repeat(128)}")

        for (first in listOf("02", "03")) assertRefused(message, first + curve.xOfNoPoint)
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val (x, y) = curve.pointWithSmallX
        val bytes = hex("04$x$y")
        val publicKey = curve.publicKeyFromBytes(bytes)
        bytes.fill(1)
        publicKey.toBytes().fill(2)
        publicKey.toBytes(compressed = false).fill(3)

        assertEquals("04$x$y", bytesToHex(publicKey.toBytes(compressed = false)))
    }

    @Test
    fun keysAreEqualWhenTheyAreTheSamePoint() {
        val (x, y) = curve.pointWithSmallX
        val (otherX, otherY) = curve.pointWithSmallY
        val publicKey = publicKey("04$x$y")

        assertEquals(publicKey("02$x"), publicKey)
        assertEquals(publicKey("02$x").hashCode(), publicKey.hashCode())
        // The point with the same x and the other y
        assertNotEquals(publicKey("03$x"), publicKey)
        assertNotEquals(publicKey("03$x").hashCode(), publicKey.hashCode())
        assertNotEquals(publicKey("04$otherX$otherY"), publicKey)
        assertNotEquals<Any>("02$x", publicKey)
        assertFalse(publicKey.equals(null))
    }

    @Test
    fun theTextOfAKeyHoldsTheCurveAndTheCompressedForm() {
        val (x, y) = curve.pointWithSmallX

        assertEquals("${curve.name} public key 02$x", publicKey("04$x$y").toString())
        assertEquals("${curve.name} public key 03$x", publicKey("03$x").toString())
    }

    // Dummy tests: signatures have no code yet. Each one calls a stub as a user of the library
    // would, and expects the error of a stub.

    private fun publicKey(): K = curve.pointWithSmallX.let { (x, y) -> publicKey("04$x$y") }

    @Test
    fun verifyIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            publicKey().verify(curve.signatureFromCompact(compactSignatureBytes), message)
        }
    }

    @Test
    fun verifyWithRequireLowSIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            publicKey().verify(curve.signatureFromCompact(compactSignatureBytes), message, requireLowS = false)
        }
    }

    @Test
    fun verifyDigestIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            publicKey().verifyDigest(curve.signatureFromCompact(compactSignatureBytes), digest)
        }
    }

    @Test
    fun verifyDigestWithRequireLowSIsNotImplementedYet() {
        assertFailsWith<NotImplementedError> {
            publicKey().verifyDigest(curve.signatureFromCompact(compactSignatureBytes), digest, requireLowS = false)
        }
    }
}
