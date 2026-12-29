package dev.eukleis.hashes

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class HkdfSha256Test {
    private val ikm = ByteArray(32) { it.toByte() }
    private val salt = ByteArray(16) { 0x5a }
    private val info = "eukleis test".encodeToByteArray()
    private val lengthsOutsideTheRange = listOf(-1, 8_161, Int.MIN_VALUE, Int.MAX_VALUE)

    @Test
    fun keysMatchRfc5869() {
        hkdfSha256Rfc5869.forEachCase { case ->
            val okm = hkdfSha256(case.bytes("IKM"), case.bytes("salt"), case.bytes("info"), case.int("L"))

            assertContentEquals(case.bytes("OKM"), okm)
        }
    }

    @Test
    fun keysMatchTheValidWycheproofVectorsAndTheOthersAreRefused() {
        hkdfSha256Wycheproof.forEachCase { case ->
            val derive = { hkdfSha256(case.bytes("ikm"), case.bytes("salt"), case.bytes("info"), case.int("size")) }

            if (case["result"] == "valid") {
                assertContentEquals(case.bytes("okm"), derive(), case["comment"])
            } else {
                assertFailsWith<IllegalArgumentException>(case["comment"]) { derive() }
            }
        }
    }

    @Test
    fun oneCallGivesTheKeysOfTheTwoSteps() {
        for (salt in listOf(null, salt)) {
            for (length in listOf(0, 1, 32, 33, 100)) {
                val okm = hkdfSha256Expand(hkdfSha256Extract(ikm, salt), info, length)

                assertContentEquals(okm, hkdfSha256(ikm, salt, info, length), "$length bytes, a salt of ${salt?.size} bytes")
            }
        }
    }

    @Test
    fun oneCallRefusesALengthOutsideItsRange() {
        for (length in lengthsOutsideTheRange) {
            assertFailsWith<IllegalArgumentException>("$length bytes") { hkdfSha256(ikm, salt, info, length) }
        }
    }

    @Test
    fun noFunctionChangesTheArraysItGets() {
        // Not from hkdfSha256Extract: a call before the copies would hide a change that it makes.
        val prk = ByteArray(32) { 0x33 }
        val arrays = listOf(ikm, salt, info, prk)
        val before = arrays.map { it.copyOf() }

        hkdfSha256Extract(ikm, salt)
        // Two blocks, so that the loop overwrites a block of its own.
        hkdfSha256Expand(prk, info, 64)
        hkdfSha256(ikm, salt, info, 64)

        for ((expected, array) in before.zip(arrays)) assertContentEquals(expected, array)
    }

    @Test
    fun pseudorandomKeysMatchRfc5869() {
        hkdfSha256Rfc5869.forEachCase { case ->
            assertContentEquals(case.bytes("PRK"), hkdfSha256Extract(case.bytes("IKM"), case.bytes("salt")))
        }
    }

    @Test
    fun aMissingSaltCountsAs32ZeroBytes() {
        // Test case 3 of RFC 5869 has an empty salt. HMAC pads its key with zeros, so an empty salt
        // and 32 zero bytes give the same.
        val case = hkdfSha256Rfc5869.cases[2]

        for (salt in listOf(null, ByteArray(0), ByteArray(32))) {
            assertContentEquals(case.bytes("PRK"), hkdfSha256Extract(case.bytes("IKM"), salt), "${salt?.size} bytes")
        }
    }

    @Test
    fun expandedKeysMatchRfc5869() {
        hkdfSha256Rfc5869.forEachCase { case ->
            assertContentEquals(case.bytes("OKM"), hkdfSha256Expand(case.bytes("PRK"), case.bytes("info"), case.int("L")))
        }
    }

    @Test
    fun aShorterOutputIsTheStartOfTheLongestOne() {
        // RFC 5869 defines the output as the first bytes of a text that does not depend on the
        // length. The Wycheproof cases of 8,160 bytes hold all of that text.
        val case = hkdfSha256Wycheproof.cases.first { it.int("size") == 8_160 }
        val prk = hkdfSha256Extract(case.bytes("ikm"), case.bytes("salt"))
        val longest = case.bytes("okm")

        // From no block to a part of the fourth, and the last two blocks.
        for (length in (0..100) + (8_097..8_160)) {
            assertContentEquals(longest.copyOf(length), hkdfSha256Expand(prk, case.bytes("info"), length), "$length bytes")
        }
    }

    @Test
    fun expandAcceptsAPseudorandomKeyOfMoreThan32Bytes() {
        // Up to 32 bytes, the output is one HMAC tag: that of info and the byte 01.
        for (size in listOf(33, 64, 65)) {
            val prk = ByteArray(size) { it.toByte() }

            assertContentEquals(hmacSha256(prk, info + 1), hkdfSha256Expand(prk, info, 32), "a key of $size bytes")
        }
    }

    @Test
    fun expandRefusesAPseudorandomKeyOfFewerThan32Bytes() {
        for (size in listOf(0, 1, 31)) {
            assertFailsWith<IllegalArgumentException>("a key of $size bytes") { hkdfSha256Expand(ByteArray(size), info, 32) }
        }
    }

    @Test
    fun expandRefusesALengthOutsideItsRange() {
        for (length in lengthsOutsideTheRange) {
            assertFailsWith<IllegalArgumentException>("$length bytes") { hkdfSha256Expand(ByteArray(32), info, length) }
        }
    }
}
