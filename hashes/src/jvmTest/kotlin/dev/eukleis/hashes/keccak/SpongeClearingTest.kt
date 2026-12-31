package dev.eukleis.hashes.keccak

import dev.eukleis.hashes.keccak256
import dev.eukleis.hashes.sha3_224
import dev.eukleis.hashes.sha3_256
import dev.eukleis.hashes.sha3_384
import dev.eukleis.hashes.sha3_512
import dev.eukleis.hashes.shake128
import dev.eukleis.hashes.shake256
import dev.eukleis.testkit.HeapDump
import dev.eukleis.testkit.nonZeroElements
import dev.eukleis.testkit.privateField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SpongeClearingTest {
    @Test
    fun theFunctionsForAWholeMessageLeaveNeitherTheMessageNorAStateOnTheHeap() {
        // Shorter than a block of each function, so that the array for a block gets all of it.
        val message = ByteArray(40) { (5 * it + 1).toByte() }

        // One dump for all functions, because it takes seconds.
        val heap = HeapDump.after {
            sha3_224(message)
            sha3_256(message)
            sha3_384(message)
            sha3_512(message)
            keccak256(message)
            shake128(message, 10)
            shake256(message, 10)
            assertFailsWith<IllegalArgumentException> { shake128(message, -1) }
            assertFailsWith<IllegalArgumentException> { shake256(message, -1) }
        }

        // No other code of this module makes an array of 25 numbers.
        assertEquals(listOf(List(25) { 0L }), heap.longArrays(25).distinct())
        for (blockSize in listOf(72, 104, 136, 144, 168)) {
            val leftovers = heap.byteArrays(blockSize).filter { it.take(message.size) == message.toList() }
            assertEquals(emptyList(), leftovers, "blocks of $blockSize bytes")
        }
    }
}

/**
 * For each array in the sponge of [hash], and in the state of the sponge, the name of its field and
 * how many elements are not 0. [hash] can be a hash or a SHAKE function.
 */
internal fun nonZeroElementsOfSponge(hash: Any): Map<String, Int> {
    val sponge = privateField(hash, "sponge")
    return nonZeroElements(sponge) + nonZeroElements(privateField(sponge, "state"))
}
