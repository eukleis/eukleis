package dev.eukleis.ciphers.aes

import dev.eukleis.testkit.nonZeroElements
import kotlin.test.Test
import kotlin.test.assertEquals

class Aes256CtrClearingTest {
    @Test
    fun clearOverwritesTheKeyStream() {
        val stream = Aes256Ctr(Aes256(key = ByteArray(32) { 7 }), nonce = ByteArray(12))
        stream.xor(ByteArray(16))
        assertEquals(mapOf("nonceColumns" to 0, "blocks" to 16, "state" to 8), nonZeroElements(stream))

        stream.clear()

        assertEquals(mapOf("nonceColumns" to 0, "blocks" to 0, "state" to 0), nonZeroElements(stream))
    }
}
