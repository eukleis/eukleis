package dev.eukleis.hashes.sha2

import dev.eukleis.hashes.Sha256
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * Compares a faster version of the algorithm with the Kotlin code. A target that has such a version
 * has a test class for it. [BlockwiseSha256Test] runs the Kotlin code with the published messages.
 */
abstract class FastSha256Test internal constructor(private val fast: () -> Sha256Algorithm) {
    private val random = Random(6)
    private val bytes = random.nextBytes(300)

    @Test
    fun messagesOfEveryLengthMatch() {
        for (size in 0..bytes.size) {
            assertContentEquals(digestOf(kotlin(), 0..<size), digestOf(fast(), 0..<size), "$size bytes")
        }
    }

    @Test
    fun messagesInRandomPartsMatch() {
        repeat(200) {
            // At most three blocks each. A part can also be empty.
            val parts = List(5) { List(2) { random.nextInt(0, 3 * Sha256.BLOCK_SIZE) }.sorted().let { (start, end) -> start..<end } }
            assertContentEquals(digestOf(kotlin(), *parts.toTypedArray()), digestOf(fast(), *parts.toTypedArray()), "$parts")
        }
    }

    @Test
    fun aCopyAndItsOriginalHashDifferentMessages() {
        // Before, at and after the end of the first block, and in the third.
        for (size in listOf(0, 1, 63, 64, 65, 130)) {
            val original = fast().apply { update(bytes, 0, size) }
            val copy = original.copy()

            // The end of one message must not end or clear the other.
            assertContentEquals(digestOf(kotlin(), 0..<size, 0..<70), digestOf(copy, 0..<70), "the copy after $size bytes")
            assertContentEquals(digestOf(kotlin(), 0..<size, 90..<200), digestOf(original, 90..<200), "the original after $size bytes")
        }
    }

    private fun kotlin() = BlockwiseSha256(hardware = null)

    private fun digestOf(hash: Sha256Algorithm, vararg parts: IntRange): ByteArray {
        for (part in parts) hash.update(bytes, part.first, part.last + 1)
        return hash.digest()
    }
}
