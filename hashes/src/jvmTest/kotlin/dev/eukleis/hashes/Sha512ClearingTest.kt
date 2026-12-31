package dev.eukleis.hashes

import dev.eukleis.testkit.nonZeroElements
import dev.eukleis.testkit.privateField
import kotlin.test.Test
import kotlin.test.assertEquals

class Sha512ClearingTest {
    @Test
    fun digestClearsTheStateAndTheMessage() {
        // One whole block, and 72 bytes that stay in the buffer.
        val hash = Sha512().update(ByteArray(200) { 7 })
        // update has already cleared the words that it derived from the block.
        assertEquals(mapOf("buffer" to 72, "words" to 8, "schedule" to 0), nonZeroElementsOf(hash))

        hash.digest()

        assertEquals(mapOf("buffer" to 0, "words" to 0, "schedule" to 0), nonZeroElementsOf(hash))
    }

    private fun nonZeroElementsOf(hash: Sha512) = nonZeroElements(hash) + nonZeroElements(privateField(hash, "state"))
}
