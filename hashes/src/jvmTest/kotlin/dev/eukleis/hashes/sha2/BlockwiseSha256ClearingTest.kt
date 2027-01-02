package dev.eukleis.hashes.sha2

import dev.eukleis.testkit.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockwiseSha256ClearingTest {
    @Test
    fun digestClearsTheStateAndTheMessage() {
        // One whole block, and 36 bytes that stay in the buffer.
        val hash = BlockwiseSha256()
        hash.update(ByteArray(100) { 7 }, 0, 100)
        // update has already cleared the words that it derived from the block.
        assertEquals(mapOf("state" to 8, "buffer" to 36, "schedule" to 0), nonZeroElements(hash))

        hash.digest()

        assertEquals(mapOf("state" to 0, "buffer" to 0, "schedule" to 0), nonZeroElements(hash))
    }
}
