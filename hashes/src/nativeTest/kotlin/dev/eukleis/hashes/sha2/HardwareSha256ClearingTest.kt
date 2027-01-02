@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.hashes.internal.sha256.eukleis_sha256_compress
import dev.eukleis.hashes.internal.sha256.eukleis_sha256_digest
import dev.eukleis.testkit.Buffer
import dev.eukleis.testkit.leftoversOf
import dev.eukleis.testkit.noLeftovers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The C code leaves nothing on the stack or in the vector registers that depends on the state or the message.
 *
 * The tests do nothing on a processor without the instructions. The C functions would end the program there.
 */
class HardwareSha256ClearingTest {
    private val message = Buffer(200)

    @Test
    fun compressLeavesNothing() {
        if (hardwareSha256 == null) return
        val state = Buffer(32)
        for (blocks in 1..2) {
            val leftovers = leftoversOf(state, message) { eukleis_sha256_compress(state.start, message.start, 5, blocks) }
            assertEquals(noLeftovers, leftovers, "$blocks blocks")
        }
    }

    @Test
    fun digestLeavesNothing() {
        if (hardwareSha256 == null) return
        val digest = Buffer(32)
        // The padding fits in the block with the end of the message, or needs another. The last one also has whole blocks.
        for (size in listOf(20, 60, 200)) {
            val leftovers = leftoversOf(message) { eukleis_sha256_digest(message.start, size, digest.start) }
            assertEquals(noLeftovers, leftovers, "$size bytes")
        }
    }
}
