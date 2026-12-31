package dev.eukleis.hashes

import dev.eukleis.hashes.keccak.nonZeroElementsOfSponge
import kotlin.test.Test
import kotlin.test.assertEquals

class KeccakHashClearingTest {
    @Test
    fun digestClearsTheStateAndTheMessage() {
        for (hash in listOf(Sha3_224(), Sha3_256(), Sha3_384(), Sha3_512(), Keccak256())) {
            // At least one whole block, and more bytes that stay in the array for a block.
            val before = nonZeroElementsOfSponge(hash.update(ByteArray(200) { 7 }))
            assertEquals(setOf("block", "lanes"), before.filterValues { it > 0 }.keys, "$hash")

            hash.digest()

            assertEquals(mapOf("block" to 0, "lanes" to 0), nonZeroElementsOfSponge(hash), "$hash")
        }
    }
}
