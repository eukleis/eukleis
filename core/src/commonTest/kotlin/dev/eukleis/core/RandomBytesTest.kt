package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class RandomBytesTest {
    @Test
    fun returnsTheNumberOfBytesAskedFor() {
        // A browser gives at most 65,536 bytes for one call of getRandomValues, and Node does the same.
        for (size in listOf(0, 1, 32, 65_535, 65_536, 65_537, 200_000)) {
            assertEquals(size, randomBytes(size).size)
        }
    }

    @Test
    fun returns32BytesWhenNoSizeIsGiven() {
        assertEquals(32, randomBytes().size)
    }

    @Test
    fun writesEveryPosition() {
        // 65,537 bytes need a second request to getRandomValues, for the last byte alone.
        val size = 65_537
        val seen = ByteArray(size)
        repeat(16) {
            val bytes = randomBytes(size)
            for (index in 0 until size) seen[index] = (seen[index].toInt() or bytes[index].toInt()).toByte()
        }

        // A position that is written stays 0 in all 16 rounds once in 2^128 runs.
        val unwritten = (0 until size).filter { seen[it] == 0.toByte() }
        assertEquals(0, unwritten.size, "positions never written, of which the first are ${unwritten.take(8)}")
    }

    @Test
    fun returnsEveryByteValue() {
        // A source that repeats one byte, or leaves a bit fixed, fails here. For random bytes, one
        // of the 256 values is missing from 65,536 of them once in about 2^362 runs.
        assertEquals(256, randomBytes(65_536).toSet().size)
    }

    @Test
    fun returnsOtherBytesOnTheNextCall() {
        assertFalse(randomBytes(32).contentEquals(randomBytes(32)))
    }

    @Test
    fun rejectsANegativeSize() {
        val error = assertFailsWith<IllegalArgumentException> { randomBytes(-1) }

        assertEquals("the number of random bytes is -1, which is negative", error.message)
    }
}
