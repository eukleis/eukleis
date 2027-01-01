package dev.eukleis.ciphers.aes

import dev.eukleis.testkit.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class Aes256CtrClearingTest {
    @Test
    fun clearOverwritesTheKeyStreamAndTheNextBlock() {
        val stream = Aes256Ctr(Aes256(key = ByteArray(32) { 7 }), firstBlock = ByteArray(16) { 7 })
        stream.xor(ByteArray(16))
        assertEquals(mapOf("nextBlock" to 4, "blocks" to 16, "state" to 8), nonZeroElements(stream))

        stream.clear()

        assertEquals(mapOf("nextBlock" to 0, "blocks" to 0, "state" to 0), nonZeroElements(stream))
    }
}
