package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.ghashResults
import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

class GhashTest {
    // Python's integers gave the results: each bit alone, ones only, and texts of every length up to
    // 64 bytes.
    @Test
    fun theResultsOfThePythonScriptMatch() {
        var count = 0
        ghashResults.forEachCase { case ->
            assertEquals(case["result"], ghash(case.bytes("key"), case.bytes("text")))
            count++
        }
        assertEquals(331, count)
    }

    // Test case 2 of the paper that defines GCM: the encrypted block, and the block with the sizes
    @Test
    fun theExampleOfTheGcmPaperMatches() {
        val key = hex("66e94bd4ef8a2c3b884cfa59ca342b2e")
        val text = hex("0388dace60b6a392f328c2b971b2fe78")
        val sizes = hex("00000000000000000000000000000080")
        assertEquals("f38cbb1ad69223dcc3457ae5b6b0f885", ghash(key, text, sizes))
    }

    // The associated data and the encrypted text are two parts, and zeros fill the last block of each.
    @Test
    fun eachPartEndsWithAWholeBlock() {
        val key = ByteArray(16) { (it * it + 5).toByte() }
        for (size in 0..33) {
            val first = ByteArray(size) { (it + 1).toByte() }
            val second = ByteArray(20) { (it + 100).toByte() }
            val filled = first.copyOf((size + 15) / 16 * 16)
            assertEquals(ghash(key, filled + second), ghash(key, first, second), "$size bytes")
        }
    }

    @Test
    fun bytesFromTheEndIndexOnDoNotCount() {
        val key = ByteArray(16) { (it * it + 5).toByte() }
        val data = ByteArray(50) { (it + 1).toByte() }
        for (end in listOf(0, 1, 15, 16, 17, 32, 49)) {
            val hash = Ghash(GhashKey(key))
            hash.update(data, end)
            assertEquals(ghash(key, data.copyOf(end)), bytesToHex(hash.digest()), "$end bytes")
        }
    }

    private fun ghash(key: ByteArray, vararg parts: ByteArray): String {
        val hash = Ghash(GhashKey(key))
        for (part in parts) hash.update(part)
        return bytesToHex(hash.digest())
    }
}
