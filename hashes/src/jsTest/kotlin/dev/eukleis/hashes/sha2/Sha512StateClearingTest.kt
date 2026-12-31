package dev.eukleis.hashes.sha2

import kotlin.test.Test
import kotlin.test.assertEquals

// The clearing tests of the JVM do not reach the class for JS.
class Sha512StateClearingTest {
    @Test
    fun addBlocksClearsTheWordsOfTheBlockAndClearTheState() {
        val state = Sha512State()
        state.addBlocks(ByteArray(SHA512_BLOCK_SIZE) { 7 }, 0, 1)
        // The state and the words that the block gave, in this order.
        assertEquals(listOf(16, 0), nonZeroElementsOf(state))

        state.clear()

        assertEquals(listOf(0, 0), nonZeroElementsOf(state))
    }

    /** The number of elements other than 0 in each private array of [state]. It has no other properties. */
    private fun nonZeroElementsOf(state: Sha512State): List<Int> =
        js("Object").values(state).unsafeCast<Array<IntArray>>().map { array -> array.count { it != 0 } }
}
