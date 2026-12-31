package dev.eukleis.hashes

import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.VectorFile
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

/**
 * The tests that the SHA-3 hashes and Keccak-256 share.
 *
 * @param messages a published file with a message of each length up to a whole block
 */
abstract class KeccakHashTest<H : KeccakHash<H>>(
    private val messages: VectorFile,
    private val blockSize: Int,
    private val newHash: () -> H,
    private val hash: (ByteArray) -> ByteArray,
) {
    // Longer than two blocks of each hash.
    private val message = ByteArray(300) { (3 * it + 1).toByte() }

    @Test
    fun digestsMatchThePublishedVectors() {
        messages.forEachCase { case -> assertContentEquals(case.bytes("MD"), hash(message(case))) }
    }

    @Test
    fun aMessageInRandomPartsHasTheDigestOfTheWholeMessage() {
        // A fixed seed, so that a failure comes back on the next run.
        val random = Random(43)

        messages.forEachCase { case ->
            val message = message(case)
            repeat(5) { assertContentEquals(case.bytes("MD"), hashInParts(message, random, longestPart = 40)) }
        }
        // Parts that start inside a block and end in a later one.
        repeat(100) {
            val message = random.nextBytes(random.nextInt(6 * blockSize))
            assertContentEquals(hash(message), hashInParts(message, random, longestPart = 3 * blockSize), "${message.size} bytes")
        }
    }

    private fun hashInParts(message: ByteArray, random: Random, longestPart: Int): ByteArray {
        val hash = newHash()
        var start = 0
        while (start < message.size) {
            // A part can also be empty.
            val end = minOf(message.size, start + random.nextInt(0, longestPart + 1))
            hash.update(message, start, end)
            start = end
        }
        return hash.digest()
    }

    @Test
    fun updateRefusesIndicesOutsideTheArrayAndKeepsTheMessage() {
        val refusing = newHash().update(message)
        val refused = listOf(
            -1 to 3, 0 to 301, 3 to 2, 301 to 301, 0 to -1,
            Int.MIN_VALUE to 300, 0 to Int.MAX_VALUE, Int.MAX_VALUE to Int.MIN_VALUE,
        )

        for ((start, end) in refused) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") { refusing.update(message, start, end) }
        }

        // An empty range at the end of the array is valid.
        refusing.update(message, 300, 300)
        assertContentEquals(hash(message), refusing.digest())
    }

    @Test
    fun updateNeitherChangesNorKeepsTheArray() {
        val hashing = newHash()

        // The first part starts a block, and the second ends it and starts another.
        for (range in listOf(0..9, 10..message.lastIndex)) {
            val part = message.sliceArray(range)
            hashing.update(part)
            assertContentEquals(message.sliceArray(range), part)
            part.fill(0x5a)
        }

        assertContentEquals(hash(message), hashing.digest())
    }

    @Test
    fun anObjectRefusesEveryCallAfterDigest() {
        val ended = newHash().update(message)
        assertContentEquals(hash(message), ended.digest())

        assertFailsWith<IllegalStateException> { ended.update(message) }
        assertFailsWith<IllegalStateException> { ended.digest() }
        assertFailsWith<IllegalStateException> { ended.copy() }
    }

    @Test
    fun aCopyAndItsOriginalHashDifferentMessages() {
        val otherEnd = ByteArray(200) { 0x5a }

        for (size in listOf(0, 1, blockSize, message.size)) {
            val original = newHash().update(message, 0, size)
            val copy = original.copy()
            original.update(message, size)
            copy.update(otherEnd)

            // The end of one message must not end or clear the other.
            assertContentEquals(hash(message.copyOf(size) + otherEnd), copy.digest(), "the copy after $size bytes")
            assertContentEquals(hash(message), original.digest(), "the original after $size bytes")
        }
    }
}

/** The message of a case. The files write an empty message as the byte 00. */
internal fun message(case: VectorCase): ByteArray = case.bytes("Msg").copyOf(case.int("Len") / 8)
