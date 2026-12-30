package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class ChaCha20ClearingTest {
    @Test
    fun clearOverwritesTheKeyAndTheLastBlock() {
        val stream = ChaCha20(key = ByteArray(32) { 7 }, nonce = ByteArray(12) { 7 })
        // A single block, because the object does not keep the blocks that it computes in pairs.
        stream.xor(ByteArray(BLOCK_SIZE))
        assertEquals(mapOf("state" to 16, "block" to 16), nonZeroElements(stream))

        stream.clear()

        assertEquals(mapOf("state" to 0, "block" to 0), nonZeroElements(stream))
    }
}
