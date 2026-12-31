package dev.eukleis.hashes

import dev.eukleis.testkit.hex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Sha512Test {
    // The first example that NIST gives for SHA-512, with its digest.
    private val message = "abc".encodeToByteArray()
    private val messageDigest = hex(
        "ddaf35a193617aba cc417349ae204131 12e6fa4e89a97ea2 0a9eeee64b55d39a " +
            "2192992a274fc1a8 36ba3c23a3feebbd 454d4423643ce80e 2a9ac94fa54ca49f",
    )

    @Test
    fun digestsMatchTheNistVectors() {
        // The short messages have every length from 0 to 128 bytes. 111 bytes are the most whose
        // padding fits in the same block, and 112 the fewest that need another.
        for (file in listOf(sha512ShortMsg, sha512LongMsg)) {
            file.forEachCase { case -> assertContentEquals(case.bytes("MD"), sha512(message(case))) }
        }
    }

    @Test
    fun outputSizeIsTheSizeOfADigest() {
        assertEquals(Sha512.OUTPUT_SIZE, sha512(message).size)
    }

    // Section 6.4 of NIST's "The Secure Hash Algorithm Validation System": each checkpoint is the
    // last of 1,000 digests, each one of the three digests before it, and seeds the next 1,000.
    @Test
    fun digestsMatchTheNistMonteCarloCheckpoints() {
        var seed = sha512Monte.cases.first().bytes("Seed")

        sha512Monte.forEachCase({ "MD" in it }) { case ->
            var third = seed
            var second = seed
            var last = seed
            repeat(1_000) {
                val next = sha512(third + second + last)
                third = second
                second = last
                last = next
            }
            assertContentEquals(case.bytes("MD"), last)
            seed = last
        }
    }

    @Test
    fun aMessageInRandomPartsHasTheDigestOfTheWholeMessage() {
        // A fixed seed, so that a failure comes back on the next run.
        val random = Random(47)

        for (file in listOf(sha512ShortMsg, sha512LongMsg)) {
            file.forEachCase { case ->
                val message = message(case)
                repeat(20) {
                    val hash = Sha512()
                    var start = 0
                    while (start < message.size) {
                        // At most three blocks. A part can also be empty.
                        val end = minOf(message.size, start + random.nextInt(0, 3 * 128))
                        hash.update(message, start, end)
                        start = end
                    }
                    assertContentEquals(case.bytes("MD"), hash.digest())
                }
            }
        }
    }

    @Test
    fun updateRefusesIndicesOutsideTheArrayAndKeepsTheMessage() {
        val hash = Sha512().update(message)
        // More than one block, so that an update without a check would hash a block and then fail.
        val data = ByteArray(200)
        val refused = listOf(
            -1 to 3, 0 to 201, 3 to 2, 201 to 201, 0 to -1,
            Int.MIN_VALUE to 200, 0 to Int.MAX_VALUE, Int.MAX_VALUE to Int.MIN_VALUE,
        )

        for ((start, end) in refused) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") { hash.update(data, start, end) }
        }

        // An empty range at the end of the array is valid.
        hash.update(data, 200, 200)
        assertContentEquals(messageDigest, hash.digest())
    }

    @Test
    fun updateNeitherChangesNorKeepsTheArray() {
        val case = sha512LongMsg.cases.first()
        val whole = message(case)
        val hash = Sha512()

        // The first part starts a block, and the second ends it and starts another.
        for (range in listOf(0..9, 10..whole.lastIndex)) {
            val part = whole.sliceArray(range)
            hash.update(part)
            assertContentEquals(whole.sliceArray(range), part)
            part.fill(0)
        }

        assertContentEquals(case.bytes("MD"), hash.digest())
    }

    @Test
    fun anObjectRefusesEveryCallAfterDigest() {
        val hash = Sha512().update(message)
        assertContentEquals(messageDigest, hash.digest())

        assertFailsWith<IllegalStateException> { hash.update(message) }
        assertFailsWith<IllegalStateException> { hash.digest() }
        assertFailsWith<IllegalStateException> { hash.copy() }
    }

    @Test
    fun aCopyAndItsOriginalHashDifferentMessages() {
        // 227 bytes, the shortest long message.
        val case = sha512LongMsg.cases.first()
        val whole = message(case)
        val otherEnd = ByteArray(140) { 0x5a }

        // Before, at and after the end of the first block, and in the second.
        for (size in listOf(0, 1, 127, 128, 129, 200)) {
            val original = Sha512().update(whole, 0, size)
            val copy = original.copy()
            original.update(whole, size)
            copy.update(otherEnd)

            // The end of one message must not end or clear the other.
            assertContentEquals(sha512(whole.copyOf(size) + otherEnd), copy.digest(), "the copy after $size bytes")
            assertContentEquals(case.bytes("MD"), original.digest(), "the original after $size bytes")
        }
    }
}
