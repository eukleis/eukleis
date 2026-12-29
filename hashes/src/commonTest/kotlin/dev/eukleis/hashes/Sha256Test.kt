package dev.eukleis.hashes

import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.hex
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class Sha256Test {
    // The first example that NIST gives for SHA-256, with its digest.
    private val message = "abc".encodeToByteArray()
    private val messageDigest = hex("ba7816bf 8f01cfea 414140de 5dae2223 b00361a3 96177a9c b410ff61 f20015ad")

    @Test
    fun digestsMatchTheNistVectors() {
        // The short messages have every length from 0 to 64 bytes. 55 bytes are the most whose
        // padding fits in the same block, and 56 the fewest that need another.
        for (file in listOf(sha256ShortMsg, sha256LongMsg)) {
            file.forEachCase { case -> assertContentEquals(case.bytes("MD"), sha256(message(case))) }
        }
    }

    // Section 6.4 of NIST's "The Secure Hash Algorithm Validation System": each checkpoint is the
    // last of 1,000 digests, each one of the three digests before it, and seeds the next 1,000.
    @Test
    fun digestsMatchTheNistMonteCarloCheckpoints() {
        var seed = sha256Monte.cases.first().bytes("Seed")

        sha256Monte.forEachCase({ "MD" in it }) { case ->
            var third = seed
            var second = seed
            var last = seed
            repeat(1_000) {
                val next = sha256(third + second + last)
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
        val random = Random(6)

        for (file in listOf(sha256ShortMsg, sha256LongMsg)) {
            file.forEachCase { case ->
                val message = message(case)
                repeat(20) {
                    val hash = Sha256()
                    var start = 0
                    while (start < message.size) {
                        // At most three blocks. A part can also be empty.
                        val end = minOf(message.size, start + random.nextInt(0, 3 * Sha256.BLOCK_SIZE))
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
        val hash = Sha256().update(message)
        // More than one block, so that an update without a check would hash a block and then fail.
        val data = ByteArray(100)
        val refused = listOf(
            -1 to 3, 0 to 101, 3 to 2, 101 to 101, 0 to -1,
            Int.MIN_VALUE to 100, 0 to Int.MAX_VALUE, Int.MAX_VALUE to Int.MIN_VALUE,
        )

        for ((start, end) in refused) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") { hash.update(data, start, end) }
        }

        // An empty range at the end of the array is valid.
        hash.update(data, 100, 100)
        assertContentEquals(messageDigest, hash.digest())
    }

    @Test
    fun updateNeitherChangesNorKeepsTheArray() {
        val case = sha256LongMsg.cases.first()
        val whole = message(case)
        val hash = Sha256()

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
        val hash = Sha256().update(message)
        assertContentEquals(messageDigest, hash.digest())

        assertFailsWith<IllegalStateException> { hash.update(message) }
        assertFailsWith<IllegalStateException> { hash.digest() }
        assertFailsWith<IllegalStateException> { hash.copy() }
    }

    @Test
    fun aCopyAndItsOriginalHashDifferentMessages() {
        val case = sha256LongMsg.cases.first()
        val whole = message(case)
        val otherEnd = ByteArray(70) { 0x5a }

        // Before, at and after the end of the first block, and in the third.
        for (size in listOf(0, 1, 63, 64, 65, 130)) {
            val original = Sha256().update(whole, 0, size)
            val copy = original.copy()
            original.update(whole, size)
            copy.update(otherEnd)

            // The end of one message must not end or clear the other.
            assertContentEquals(sha256(whole.copyOf(size) + otherEnd), copy.digest(), "the copy after $size bytes")
            assertContentEquals(case.bytes("MD"), original.digest(), "the original after $size bytes")
        }
    }

    /** The files write the empty message as the byte 00 with a length of 0 bits. */
    private fun message(case: VectorCase): ByteArray = case.bytes("Msg").copyOf(case.int("Len") / 8)
}
