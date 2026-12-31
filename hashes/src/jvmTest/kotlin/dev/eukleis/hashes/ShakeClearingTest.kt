package dev.eukleis.hashes

import dev.eukleis.hashes.keccak.nonZeroElementsOfSponge
import kotlin.test.Test
import kotlin.test.assertEquals

class ShakeClearingTest {
    @Test
    fun digestClearsTheStateAndTheOutput() {
        for (shake in listOf(Shake128(), Shake256())) {
            // squeeze leaves the rest of a block of output for the next call.
            shake.update(ByteArray(200) { 7 }).squeeze(10)
            val before = nonZeroElementsOfSponge(shake)
            assertEquals(setOf("block", "lanes"), before.filterValues { it > 0 }.keys, "$shake")

            shake.digest(10)

            assertEquals(mapOf("block" to 0, "lanes" to 0), nonZeroElementsOfSponge(shake), "$shake")
        }
    }
}
