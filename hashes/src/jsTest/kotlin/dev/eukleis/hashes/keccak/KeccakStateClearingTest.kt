package dev.eukleis.hashes.keccak

import kotlin.test.Test
import kotlin.test.assertEquals

// The clearing tests of the JVM do not reach the class for JS.
class KeccakStateClearingTest {
    @Test
    fun clearOverwritesBothArrays() {
        val state = KeccakState()
        state.xor(ByteArray(200) { 7 }, 0, 200)
        state.permute()
        assertEquals(listOf(true, true), arraysOf(state).map { array -> array.any { it != 0 } })

        state.clear()

        assertEquals(listOf(List(50) { 0 }, List(50) { 0 }), arraysOf(state).map { it.toList() })
    }

    /** The private arrays of [state]. It has no other properties. */
    private fun arraysOf(state: KeccakState): List<IntArray> =
        js("Object").values(state).unsafeCast<Array<IntArray>>().toList()
}
