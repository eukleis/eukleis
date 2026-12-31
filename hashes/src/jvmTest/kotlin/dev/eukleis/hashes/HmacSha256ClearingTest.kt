package dev.eukleis.hashes

import dev.eukleis.testkit.nonZeroElements
import dev.eukleis.testkit.privateField
import kotlin.test.Test
import kotlin.test.assertEquals

class HmacSha256ClearingTest {
    private val hmac = HmacSha256(ByteArray(32) { 7 })
    private val hashes = listOf("inner", "outer").associateWith { privateField(hmac, it) }

    @Test
    fun theConstructorLeavesOnlyTheStateOfTheTwoHashes() {
        // The key can be computed from the schedule of its block, but not from the state.
        for ((name, hash) in hashes) {
            assertEquals(mapOf("state" to 8, "buffer" to 0, "schedule" to 0), nonZeroElements(hash), name)
        }
    }

    @Test
    fun digestClearsBothHashes() {
        hmac.update(ByteArray(100) { 7 }).digest()

        for ((name, hash) in hashes) {
            assertEquals(mapOf("state" to 0, "buffer" to 0, "schedule" to 0), nonZeroElements(hash), name)
        }
    }
}
