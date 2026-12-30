package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class Poly1305ClearingTest {
    @Test
    fun digestOverwritesTheKeyAndTheAccumulator() {
        val poly1305 = Poly1305(key = ByteArray(32) { 7 })
        poly1305.update(ByteArray(16) { 7 })
        assertEquals(mapOf("r" to 6, "s" to 4, "h" to 6), nonZeroElements(poly1305))

        poly1305.digest()

        assertEquals(mapOf("r" to 0, "s" to 0, "h" to 0), nonZeroElements(poly1305))
    }
}
