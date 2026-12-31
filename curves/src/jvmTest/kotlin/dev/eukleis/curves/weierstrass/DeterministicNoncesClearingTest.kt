package dev.eukleis.curves.weierstrass

import dev.eukleis.testkit.nonZeroElements
import dev.eukleis.testkit.privateField
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeterministicNoncesClearingTest {
    private val nonces = DeterministicNonces(privateKey = ByteArray(32) { 7 }, digest = ByteArray(32) { 1 }, extraEntropy = null)

    private fun fields() = listOf("key", "value").map { privateField(nonces, it) as ByteArray }

    @Test
    fun aNewArrayClearsTheOneItReplaces() {
        val old = fields()
        for (array in old) assertTrue(array.any { it != 0.toByte() })

        // The first nonce needs no new key, and the second one does.
        repeat(2) { nonces.next() }

        for (array in old) assertContentEquals(ByteArray(32), array)
    }

    @Test
    fun clearClearsBothArrays() {
        nonces.next()
        for (array in fields()) assertTrue(array.any { it != 0.toByte() })

        nonces.clear()

        assertEquals(mapOf("key" to 0, "value" to 0), nonZeroElements(nonces))
    }
}
