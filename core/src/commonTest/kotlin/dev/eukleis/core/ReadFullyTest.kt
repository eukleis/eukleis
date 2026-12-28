package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReadFullyTest {
    /**
     * Runs `readFully` against a source that delivers the counts in [deliveries], one for each
     * request, or all that each request asks for. Returns the requests as (offset, length).
     */
    private fun requests(size: Int, maxChunk: Int, deliveries: List<Int>? = null): List<Pair<Int, Int>> {
        val requests = mutableListOf<Pair<Int, Int>>()
        readFully(size, maxChunk) { offset, length ->
            requests += offset to length
            if (deliveries == null) length else deliveries[requests.size - 1]
        }
        return requests
    }

    @Test
    fun asksForNoMoreThanTheLimitInOneRequest() {
        assertEquals(listOf(0 to 32), requests(size = 32, maxChunk = 65_536))
        assertEquals(listOf(0 to 65_536), requests(size = 65_536, maxChunk = 65_536))
        assertEquals(listOf(0 to 65_536, 65_536 to 1), requests(size = 65_537, maxChunk = 65_536))
        assertEquals(
            listOf(0 to 65_536, 65_536 to 65_536, 131_072 to 18_928),
            requests(size = 150_000, maxChunk = 65_536),
        )
    }

    @Test
    fun asksForNothingWhenTheSizeIsZero() {
        assertEquals(emptyList(), requests(size = 0, maxChunk = 65_536))
    }

    @Test
    fun asksAgainFromWhereAShortDeliveryStopped() {
        // The source delivers 30 bytes, then none, as an interrupted call does, then 69, then the last one.
        assertEquals(
            listOf(0 to 100, 30 to 70, 30 to 70, 99 to 1),
            requests(size = 100, maxChunk = 256, deliveries = listOf(30, 0, 69, 1)),
        )
    }

    @Test
    fun failsWhenTheSourceReportsMoreBytesThanTheRequestOrFewerThanNone() {
        val tooMany = assertFailsWith<IllegalStateException> { requests(size = 10, maxChunk = 256, deliveries = listOf(4, 7)) }
        assertEquals("the random source reports 7 bytes for a request of 6", tooMany.message)

        val negative = assertFailsWith<IllegalStateException> { requests(size = 10, maxChunk = 256, deliveries = listOf(-1)) }
        assertEquals("the random source reports -1 bytes for a request of 10", negative.message)
    }
}
