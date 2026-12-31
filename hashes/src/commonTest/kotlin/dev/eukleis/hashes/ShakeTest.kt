@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.testkit.VectorFile
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

/** The tests that SHAKE128 and SHAKE256 share. */
abstract class ShakeTest<S : Shake<S>>(
    private val messages: VectorFile,
    private val outputs: VectorFile,
    private val checkpoints: VectorFile,
    private val examples: VectorFile,
    private val blockSize: Int,
    private val newShake: () -> S,
    private val shake: (ByteArray, Int) -> ByteArray,
) {
    // Longer than a block of each function, and an output of more than four blocks.
    private val message = ByteArray(200) { (3 * it + 1).toByte() }
    private val output = shake(message, 800)

    @Test
    fun outputsOfMessagesOfEveryLengthMatchTheNistVectors() {
        messages.forEachCase { case ->
            assertContentEquals(case.bytes("Output"), shake(message(case), case.int("Outputlen") / 8))
        }
    }

    @Test
    fun outputsOfManyLengthsMatchTheNistVectors() {
        outputs.forEachCase { case ->
            assertContentEquals(case.bytes("Output"), shake(case.bytes("Msg"), case.int("Outputlen") / 8))
        }
    }

    // The outputs of the two tests above are at most 140 bytes for SHAKE128, less than one block.
    @Test
    fun outputsOfSeveralBlocksMatchTheNistExamples() {
        examples.forEachCase { case ->
            assertContentEquals(case.bytes("Output"), shake(message(case), case.int("Outputlen") / 8))
        }
    }

    // Section 6.3.3 of NIST's "The Secure Hash Algorithm 3 Validation System": each checkpoint is
    // the last of 1,000 outputs. The next message is the first 16 bytes of an output, with zeros
    // after a shorter one. The last two bytes of an output give the length of the next.
    @Test
    fun outputsMatchTheNistMonteCarloCheckpoints() {
        val first = checkpoints.cases.first()
        val shortest = first.int("Minimum Output Length (bits)") / 8
        val longest = first.int("Maximum Output Length (bits)") / 8
        var last = first.bytes("Msg")
        var length = longest

        checkpoints.forEachCase({ "Output" in it }) { case ->
            repeat(1_000) {
                last = shake(last.copyOf(16), length)
                val number = ((last[length - 2].toInt() and 0xff) shl 8) or (last[length - 1].toInt() and 0xff)
                length = shortest + number % (longest - shortest + 1)
            }
            assertContentEquals(case.bytes("Output"), last)
        }
    }

    @Test
    fun aMessageInRandomPartsHasTheOutputOfTheWholeMessage() {
        // A fixed seed, so that a failure comes back on the next run.
        val random = Random(43)

        repeat(100) {
            val message = random.nextBytes(random.nextInt(4 * blockSize))
            val inParts = newShake()
            var start = 0
            while (start < message.size) {
                // A part can also be empty.
                val end = minOf(message.size, start + random.nextInt(0, 2 * blockSize))
                inParts.update(message, start, end)
                start = end
            }
            assertContentEquals(shake(message, 100), inParts.digest(100), "${message.size} bytes")
        }
    }

    @Test
    fun outputInRandomPartsIsTheWholeOutput() {
        val random = Random(43)

        repeat(100) {
            val inParts = newShake().update(message)
            var parts = ByteArray(0)
            while (parts.size < 400) parts += inParts.squeeze(random.nextInt(0, 200))
            // digest gives the bytes after those of squeeze.
            parts += inParts.digest(output.size - parts.size)

            assertContentEquals(output, parts)
        }
    }

    @Test
    fun aShorterOutputIsTheStartOfALongerOne() {
        for (length in listOf(0, 1, blockSize - 1, blockSize, blockSize + 1, 2 * blockSize)) {
            assertContentEquals(output.copyOf(length), shake(message, length), "$length bytes")
        }
    }

    @Test
    fun squeezeIntoWritesTheSameBytesAndNothingOutsideItsRange() {
        // One block, several, a part of one, and the rest of that one with a new block after it.
        val lengths = listOf(blockSize, 2 * blockSize, 10, blockSize, 0)
        // Longer than a block, so that a whole block too many would fit into the array.
        val after = ByteArray(blockSize + 1) { 0x5a }
        val writing = newShake().update(message)
        var start = 0
        for (length in lengths) {
            val array = ByteArray(3 + length + after.size) { 0x5a }
            writing.squeezeInto(array, 3, 3 + length)

            val expected = ByteArray(3) { 0x5a } + output.copyOfRange(start, start + length) + after
            assertContentEquals(expected, array, "$length bytes from byte $start of the output")
            start += length
        }
        assertContentEquals(output.copyOfRange(start, start + 20), writing.squeeze(20))
    }

    @Test
    fun squeezeIntoRefusesIndicesOutsideTheArrayAndKeepsTheOutput() {
        val refusing = newShake().update(message, 0, 100)

        for ((start, end) in listOf(-1 to 3, 0 to 101, 3 to 2, 101 to 101, 0 to Int.MAX_VALUE)) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") {
                refusing.squeezeInto(ByteArray(100), start, end)
            }
        }

        // A refused call does not end the message either.
        assertContentEquals(output, refusing.update(message, 100).digest(output.size))
    }

    @Test
    fun updateRefusesIndicesOutsideTheArrayAndKeepsTheMessage() {
        val refusing = newShake().update(message)

        for ((start, end) in listOf(-1 to 3, 0 to 201, 3 to 2, 201 to 201, 0 to Int.MAX_VALUE)) {
            assertFailsWith<IndexOutOfBoundsException>("from $start to $end") { refusing.update(message, start, end) }
        }

        assertContentEquals(output, refusing.digest(output.size))
    }

    @Test
    fun aNegativeLengthIsRefusedAndKeepsTheMessage() {
        val refusing = newShake().update(message, 0, 100)

        assertFailsWith<IllegalArgumentException> { shake(message, -1) }
        assertFailsWith<IllegalArgumentException> { refusing.squeeze(-1) }
        assertFailsWith<IllegalArgumentException> { refusing.digest(Int.MIN_VALUE) }

        assertContentEquals(output, refusing.update(message, 100).digest(output.size))
    }

    @Test
    fun theFirstSqueezeEndsTheMessage() {
        // Also a call that asks for no bytes.
        for (length in listOf(0, 1, blockSize)) {
            val squeezed = newShake().update(message)
            squeezed.squeeze(length)

            assertFailsWith<IllegalStateException>("$length bytes") { squeezed.update(message) }
            assertContentEquals(output.copyOfRange(length, output.size), squeezed.digest(output.size - length), "$length bytes")
        }
    }

    @Test
    fun anObjectRefusesEveryCallAfterDigest() {
        val ended = newShake().update(message)
        assertContentEquals(output, ended.digest(output.size))

        assertFailsWith<IllegalStateException> { ended.update(message) }
        assertFailsWith<IllegalStateException> { ended.squeeze(1) }
        assertFailsWith<IllegalStateException> { ended.squeezeInto(ByteArray(1), 0, 1) }
        assertFailsWith<IllegalStateException> { ended.digest(1) }
        assertFailsWith<IllegalStateException> { ended.copy() }
    }

    @Test
    fun aCopyHasTheMessageOfItsOriginalAndBothGoTheirOwnWay() {
        val otherEnd = ByteArray(200) { 0x5a }
        val original = newShake().update(message, 0, 150)
        val copy = original.copy()
        original.update(message, 150)

        assertContentEquals(shake(message.copyOf(150) + otherEnd, 50), copy.update(otherEnd).digest(50))
        assertContentEquals(output, original.digest(output.size))
    }

    @Test
    fun aCopyContinuesTheOutputWhereItsOriginalWas() {
        for (length in listOf(0, 10, blockSize, blockSize + 10)) {
            val original = newShake().update(message)
            original.squeeze(length)
            val copy = original.copy()

            assertContentEquals(output.copyOfRange(length, output.size), copy.digest(output.size - length), "the copy after $length bytes")
            assertContentEquals(output.copyOfRange(length, output.size), original.digest(output.size - length), "the original after $length bytes")
        }
    }
}

class Shake128Test : ShakeTest<Shake128>(
    shake128ShortMsg, shake128VariableOut, shake128Monte, shake128Examples, blockSize = 168, ::Shake128, ::shake128,
)

class Shake256Test : ShakeTest<Shake256>(
    shake256ShortMsg, shake256VariableOut, shake256Monte, shake256Examples, blockSize = 136, ::Shake256, ::shake256,
)
