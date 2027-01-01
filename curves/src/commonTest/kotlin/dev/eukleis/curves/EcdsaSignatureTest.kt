package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/** The tests of the signatures, which every curve shares. A class for each curve extends this one. */
internal abstract class EcdsaSignatureTest<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>>(
    private val curve: CurveKeys<K, S>,
) {
    private val one = "1".padStart(64, '0')

    private fun fromCompact(hex: String, recoveryId: Int? = null): S = curve.signatureFromCompact(hex(hex), recoveryId)

    private fun fromDer(hex: String, recoveryId: Int? = null): S = curve.signatureFromDer(hex(hex), recoveryId)

    private fun assertRefused(message: String, input: String, read: () -> S) {
        val failure = assertFailsWith<IllegalArgumentException>(input) { read() }
        assertEquals(message, failure.message, input)
    }

    /** 32 bytes of a number, and its integer in DER, written by the rules of X.690, section 8.3. */
    private fun numbers(): List<Pair<String, String>> {
        val largest = curve.aroundOrder[0]
        return listOf(
            one to "020101",
            "7f".padStart(64, '0') to "02017f",
            // The highest bit is the sign, so these get a zero byte in front.
            "80".padStart(64, '0') to "02020080",
            "ff".padStart(64, '0') to "020200ff",
            "0100".padStart(64, '0') to "02020100",
            "00" + "7f" + "11".repeat(30) to "021f7f" + "11".repeat(30),
            "00" + "80" + "11".repeat(30) to "02200080" + "11".repeat(30),
            "7f" + "00".repeat(31) to "02207f" + "00".repeat(31),
            "80" + "00".repeat(31) to "02210080" + "00".repeat(31),
            largest to "022100$largest",
        )
    }

    @Test
    fun bothFormsOfASignatureAreReadAndWritten() {
        for ((r, rInDer) in numbers()) {
            for ((s, sInDer) in numbers()) {
                val size = (rInDer.length + sInDer.length) / 2
                val der = "30" + size.toString(16).padStart(2, '0') + rInDer + sInDer
                for (signature in listOf(fromCompact(r + s), fromDer(der))) {
                    assertEquals(r + s, bytesToHex(signature.toCompact()))
                    assertEquals(der, bytesToHex(signature.toDer()))
                }
            }
        }
    }

    @Test
    fun otherLengthsOfTheCompactFormAreRefused() {
        for (size in listOf(0, 1, 32, 63, 65, 128)) {
            assertRefused("a signature in compact form has 64 bytes, not $size", "$size bytes") {
                curve.signatureFromCompact(ByteArray(size) { 1 }, null)
            }
        }
    }

    @Test
    fun numbersOutsideTheRangeAreRefused() {
        val (_, order, aboveOrder) = curve.aroundOrder
        for (number in listOf("0".repeat(64), order, aboveOrder, "f".repeat(64))) {
            val rIsOutside = "r of the signature is not a number from 1 to n-1"
            val sIsOutside = "s of the signature is not a number from 1 to n-1"
            assertRefused(rIsOutside, number) { fromCompact(number + one) }
            assertRefused(sIsOutside, number) { fromCompact(one + number) }

            val inDer = if (number.startsWith("00")) "020100" else "022100$number"
            val size = (inDer.length / 2 + 3).toString(16).padStart(2, '0')
            assertRefused(rIsOutside, inDer) { fromDer("30${size}${inDer}020101") }
            assertRefused(sIsOutside, inDer) { fromDer("30${size}020101$inDer") }
        }
        // 2^256, the first number that has more than 32 bytes, and one with more than 70 bytes
        for (number in listOf("022101" + "00".repeat(32), "024601" + "00".repeat(69))) {
            val size = (number.length / 2 + 3).toString(16)
            assertRefused("r of the signature is not a number from 1 to n-1", number) { fromDer("30${size}${number}020101") }
            assertRefused("s of the signature is not a number from 1 to n-1", number) { fromDer("30${size}020101$number") }
        }
    }

    // Each line breaks one rule in the encoding of r = 1 and s = 1, which is 3006020101020101.
    @Test
    fun otherEncodingsThanDerAreRefused() {
        val noSequence = "the signature is not in DER: it is not one sequence with a length in its shortest form"
        for (encoding in listOf(
            "",
            "30",
            // another tag
            "0006020101020101",
            "3106020101020101",
            // a byte after the sequence, a length that is too large, one that is too small
            "300602010102010100",
            "3007020101020101",
            "3005020101020101",
            // the longer and the open form of a length, which BER allows
            "308106020101020101",
            "30820006020101020101",
            "30800201010201010000",
            // 128 bytes are too many for one byte of length.
            "3080" + "027b" + "01".repeat(123) + "020101",
        )) {
            assertRefused(noSequence, encoding) { fromDer(encoding) }
        }

        val rIsNoInteger = "the signature is not in DER: r is not an integer in its shortest form"
        for (encoding in listOf(
            "3000",
            "300102",
            "3006030101020101",
            // no byte, a zero byte too many, a negative number
            "30050200020101",
            "300702020001020101",
            "300702020000020101",
            "3006020181020101",
            "3006020180020101",
            // a length past the end, and the longer form of a length
            "3006027f01020101",
            "3003020201",
            "300702810101020101",
        )) {
            assertRefused(rIsNoInteger, encoding) { fromDer(encoding) }
        }

        val sIsNoInteger = "the signature is not in DER: s is not an integer in its shortest form"
        for (encoding in listOf(
            "3003020101",
            "300402010102",
            "3006020101030101",
            "30050201010200",
            "300702010102020001",
            "3006020101020181",
            "3006020101020201",
            "300602010102ff01",
            "300702010102810101",
            // r takes the bytes of s.
            "3006020401020101",
        )) {
            assertRefused(sIsNoInteger, encoding) { fromDer(encoding) }
        }

        for (encoding in listOf("300702010102010100", "3009020101020101020101", "30080201010201010500")) {
            assertRefused("the signature is not in DER: the sequence holds more than r and s", encoding) { fromDer(encoding) }
        }
    }

    // Kotlin/JS does not notice a read after the end of an array.
    @Test
    fun aSignatureThatIsCutOffIsRefused() {
        val largest = curve.aroundOrder[0]
        val der = hex("3046022100${largest}022100$largest")
        for (size in 0 until der.size) {
            val start = der.copyOf(size)
            assertFailsWith<IllegalArgumentException>("$size bytes") { curve.signatureFromDer(start, null) }
            // The length fits the bytes that are left.
            if (size < 2) continue
            start[1] = (size - 2).toByte()
            assertFailsWith<IllegalArgumentException>("$size bytes") { curve.signatureFromDer(start, null) }
        }
    }

    @Test
    fun theRecoveryIdIsKept() {
        assertEquals(null, fromCompact(one + one).recoveryId)
        assertEquals(null, fromDer("3006020101020101").recoveryId)
        for (recoveryId in 0..3) {
            assertEquals(recoveryId, fromCompact(one + one, recoveryId).recoveryId)
            assertEquals(recoveryId, fromDer("3006020101020101", recoveryId).recoveryId)
        }
        for (recoveryId in listOf(-1, 4, 27, 255, Int.MIN_VALUE)) {
            val message = "a recovery id is a number from 0 to 3, not $recoveryId"
            assertRefused(message, "compact") { fromCompact(one + one, recoveryId) }
            assertRefused(message, "DER") { fromDer("3006020101020101", recoveryId) }
        }
    }

    @Test
    fun sIsLowUpToHalfOfTheOrder() {
        val (half, aboveHalf) = curve.aroundHalfOfOrder
        for (low in listOf(one, half)) assertEquals(true, fromCompact(one + low).isLowS, low)
        for (high in listOf(aboveHalf, curve.aroundOrder[0])) assertEquals(false, fromCompact(one + high).isLowS, high)
        // r does not count.
        assertEquals(true, fromCompact(curve.aroundOrder[0] + one).isLowS)
        assertEquals(false, fromCompact(one + curve.aroundOrder[0]).isLowS)
    }

    @Test
    fun aSignatureDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = ByteArray(64) { 1 }
        val signature = curve.signatureFromCompact(bytes, null)
        bytes.fill(2)
        signature.toCompact().fill(3)
        signature.toDer().fill(4)

        assertEquals("01".repeat(64), bytesToHex(signature.toCompact()))
    }

    @Test
    @Suppress("EqualsNullCall")
    fun signaturesAreEqualWhenTheirNumbersAndRecoveryIdsAre() {
        val two = "2".padStart(64, '0')
        val signature = fromCompact(one + two, recoveryId = 1)

        assertEquals(fromDer("3006020101020102", recoveryId = 1), signature)
        assertEquals(fromDer("3006020101020102", recoveryId = 1).hashCode(), signature.hashCode())
        for (other in listOf(
            fromCompact(one + two, recoveryId = 0),
            fromCompact(one + two),
            fromCompact(one + one, recoveryId = 1),
            fromCompact(two + two, recoveryId = 1),
        )) {
            assertNotEquals(other, signature)
            assertNotEquals(other.hashCode(), signature.hashCode())
        }
        assertFalse(signature.equals(curve.otherCurvesSignature(hex(one + two), 1)))
        assertFalse(signature.equals(null))
        assertNotEquals<Any>(one + two, signature)
    }

    // For most of these signatures, ids 2 and 3 have no key: r + n is p or more.
    @Test
    fun recoveryGivesTheKeyOrAnError() {
        curve.forEachCaseOf(ecdsaRecoveries) { case ->
            val signature = fromCompact(case["r"] + case["s"], case.int("recoveryId"))
            val digest = case.bytes("digest")
            if (case["publicKey"] == "none") {
                val failure = assertFailsWith<IllegalArgumentException> { signature.recoverPublicKeyFromDigest(digest) }
                assertEquals("no public key fits r, s and the recovery id of the signature", failure.message)
            } else {
                val publicKey = signature.recoverPublicKeyFromDigest(digest)
                assertEquals("04${case["publicKey"]}", bytesToHex(publicKey.toBytes(compressed = false)))
                assertEquals(true, publicKey.verifyDigest(signature, digest, requireLowS = false))
            }
        }
    }

    @Test
    fun recoveryGivesTheKeyOfTheSigner() {
        curve.forEachCaseOf(ecdsaSignatures) { case ->
            val signature = fromCompact(case["r"] + case["s"], case.int("recoveryId"))
            val publicKey = signature.recoverPublicKeyFromDigest(case.bytes("digest"))
            assertEquals(curve.privateKeyFromBytes(case.bytes("d")).publicKey, publicKey)
        }

        val privateKey = curve.generatePrivateKey()
        assertEquals(privateKey.publicKey, privateKey.sign(message).recoverPublicKey(message))
        assertEquals(privateKey.publicKey, privateKey.sign(message).recoverPublicKeyFromDigest(digest))
        assertNotEquals(privateKey.publicKey, privateKey.sign(message).recoverPublicKey("abd".encodeToByteArray()))
    }

    @Test
    fun recoveryNeedsARecoveryIdAndADigestOf32Bytes() {
        val signature = fromCompact(one + one)
        for (recover in listOf({ signature.recoverPublicKey(message) }, { signature.recoverPublicKeyFromDigest(digest) })) {
            val failure = assertFailsWith<IllegalStateException> { recover() }
            assertEquals("the signature has no recovery id", failure.message)
        }
        for (size in listOf(0, 20, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> {
                fromCompact(one + one, recoveryId = 0).recoverPublicKeyFromDigest(ByteArray(size))
            }
            assertEquals("a digest has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun theTextOfASignatureHoldsTheCurveTheNumbersAndTheRecoveryId() {
        val s = curve.aroundOrder[0]

        assertEquals("${curve.name} signature $one$s", fromCompact(one + s).toString())
        assertEquals("${curve.name} signature $one$s, recovery id 0", fromCompact(one + s, recoveryId = 0).toString())
    }
}
