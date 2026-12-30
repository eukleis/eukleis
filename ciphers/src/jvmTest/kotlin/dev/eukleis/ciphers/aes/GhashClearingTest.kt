package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class GhashClearingTest {
    @Test
    fun digestOverwritesTheSum() {
        val ghash = Ghash(GhashKey(block = ByteArray(16) { 7 }))
        ghash.update(ByteArray(16) { 7 })
        assertEquals(mapOf("sum" to 2), nonZeroElements(ghash))

        ghash.digest()

        assertEquals(mapOf("sum" to 0), nonZeroElements(ghash))
    }
}
