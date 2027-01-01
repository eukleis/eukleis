package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.hashes.sha256
import dev.eukleis.testkit.VectorCase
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
    @Suppress("EqualsNullCall")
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

    /** The key of a Wycheproof case for ECDSA. */
    private fun publicKey(case: VectorCase): K = curve.publicKeyFromBytes(case.bytes("publicKey.uncompressed"))

    // Wycheproof does not ask for a low s in these two files.
    @Test
    fun theSignaturesOfWycheproofGetTheirResults() {
        for ((vectors, read) in listOf(
            curve.ecdsaDerVectors to curve.signatureFromDer,
            curve.ecdsaP1363Vectors to curve.signatureFromCompact,
        )) {
            vectors.forEachCase { case ->
                val isValid = signatureOrNull { read(case.bytes("sig"), null) }
                    ?.let { publicKey(case).verify(it, case.bytes("msg"), requireLowS = false) }
                assertEquals(case["result"] == "valid", isValid ?: false)
            }
        }
    }

    @Test
    fun theCallerOrTheCurveDecidesAboutAHighS() {
        val kinds = HashSet<Boolean>()
        // One group of valid cases, because all of them take 14 s on JS.
        curve.ecdsaDerVectors.forEachCase({ it["result"] == "valid" && "SpecialCaseHash" in it.list("flags") }) { case ->
            val publicKey = publicKey(case)
            val signature = curve.signatureFromDer(case.bytes("sig"), null)
            val message = case.bytes("msg")
            val isLow = signature.isLowS
            kinds += isLow

            assertEquals(isLow || !curve.requiresLowS, publicKey.verify(signature, message), "verify")
            assertEquals(isLow, publicKey.verify(signature, message, requireLowS = true), "verify, true")
            assertEquals(true, publicKey.verify(signature, message, requireLowS = false), "verify, false")

            val digest = sha256(message)
            assertEquals(isLow || !curve.requiresLowS, publicKey.verifyDigest(signature, digest), "verifyDigest")
            assertEquals(isLow, publicKey.verifyDigest(signature, digest, requireLowS = true), "verifyDigest, true")
            assertEquals(true, publicKey.verifyDigest(signature, digest, requireLowS = false), "verifyDigest, false")
        }
        assertEquals(setOf(true, false), kinds)
    }

    @Test
    fun aSignatureIsOfOneDigestAndOneKey() {
        // Not the point with the other y of the key: a signature of the digest 0 is of both keys.
        val otherKey = curve.pointWithSmallX.let { (x, y) -> publicKey("04$x$y") }
        curve.forEachCaseOf(ecdsaSignatures) { case ->
            val signature = curve.signatureFromCompact(case.bytes("r") + case.bytes("s"), null)
            val publicKey = curve.privateKeyFromBytes(case.bytes("d")).publicKey
            val digest = case.bytes("digest")
            assertEquals(true, publicKey.verifyDigest(signature, digest))

            val otherDigest = digest.copyOf().also { it[31] = (it[31] + 1).toByte() }
            assertEquals(false, otherKey.verifyDigest(signature, digest), "another key")
            assertEquals(false, publicKey.verifyDigest(signature, otherDigest), "another digest")
        }
    }

    @Test
    fun otherLengthsOfADigestAreRefused() {
        val (x, y) = curve.pointWithSmallX
        val signature = curve.signatureFromCompact(ByteArray(64) { 1 }, null)
        for (size in listOf(0, 20, 31, 33, 64)) {
            val message = "a digest has 32 bytes, not $size"
            for (verify in listOf<(ByteArray) -> Boolean>(
                { publicKey("04$x$y").verifyDigest(signature, it) },
                { publicKey("04$x$y").verifyDigest(signature, it, requireLowS = true) },
                { publicKey("04$x$y").verifyDigest(signature, it, requireLowS = false) },
            )) {
                val failure = assertFailsWith<IllegalArgumentException> { verify(ByteArray(size)) }
                assertEquals(message, failure.message)
            }
        }
    }
}

/** The signature that [read] returns, or null when it refuses the bytes. */
internal fun <S> signatureOrNull(read: () -> S): S? =
    try {
        read()
    } catch (_: IllegalArgumentException) {
        null
    }
