package dev.eukleis.pq

import dev.eukleis.testkit.HeapDump
import dev.eukleis.testkit.withSecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * What the functions of ML-KEM leave on the heap. Each test calls a function with two secrets, and
 * looks for arrays that only the calls with one of them left.
 *
 * The tests use ML-KEM-768, and the other parameter sets run the same code.
 */
class MlKemClearingTest {
    /** The seeds d and z of a private key. No two bytes of a seed are the same. */
    private fun seed(first: Int) = ByteArray(64) { (first + it).toByte() }

    private val publicKey = MlKem768.PrivateKey.fromSeed(seed(1)).publicKey

    @Test
    fun aNewKeyLeavesOnlyItself() {
        val (arrays, otherArrays) = arraysAfter(
            { MlKem768.PrivateKey.fromSeed(seed(5)).publicKey },
            { MlKem768.PrivateKey.fromSeed(seed(105)).publicKey },
        )

        // The key holds the seed, and z once more.
        for ((found, seed) in listOf(arrays to seed(5).toList(), otherArrays to seed(105).toList())) {
            assertEquals(setOf<List<Number>>(seed, seed.drop(32)), found)
        }
    }

    @Test
    fun encapsulateLeavesOnlyItsResult() {
        // Before the dumps, because the first use of the key computes more.
        publicKey.encapsulate()
        val messages = listOf(50, 150).map { first -> ByteArray(32) { (first + it).toByte() } }
        val (arrays, otherArrays) = arraysAfter(
            { withSecureRandom(messages[0]) { publicKey.encapsulate() } },
            { withSecureRandom(messages[1]) { publicKey.encapsulate() } },
        )

        for ((found, message) in listOf(arrays to messages[0], otherArrays to messages[1])) {
            val encapsulation = withSecureRandom(message) { publicKey.encapsulate() }
            assertEquals(setOf<List<Number>>(encapsulation.sharedSecret.toList(), encapsulation.ciphertext.toList()), found)
        }
    }

    // The test holds the message itself, so the test above cannot find a second copy.
    @Test
    fun encapsulateLeavesNoCopyOfTheMessage() {
        val message = ByteArray(32) { (50 + it).toByte() }
        val heap = HeapDump.after { withSecureRandom(message) { publicKey.encapsulate() } }

        assertEquals(1, heap.byteArrays(32).count { it == message.toList() }, "arrays with the message, one of them the test's")
    }

    // The ciphertext is right for the first key and wrong for the second one.
    @Test
    fun decapsulateLeavesOnlyItsResult() {
        val privateKey = MlKem768.PrivateKey.fromSeed(seed(1))
        val otherPrivateKey = MlKem768.PrivateKey.fromSeed(seed(101))
        val ciphertext = publicKey.encapsulate().ciphertext
        // Before the dumps, because the first use of a key computes more.
        for (key in listOf(privateKey, otherPrivateKey)) key.decapsulate(ciphertext)
        val (arrays, otherArrays) = arraysAfter({ privateKey.decapsulate(ciphertext) }, { otherPrivateKey.decapsulate(ciphertext) })

        assertEquals(setOf<List<Number>>(privateKey.decapsulate(ciphertext).toList()), arrays, "the right key")
        assertEquals(setOf<List<Number>>(otherPrivateKey.decapsulate(ciphertext).toList()), otherArrays, "the wrong key")
    }

    @Test
    fun fromSeedMakesNoCopyOfAnArrayWithAnotherSize() {
        val bytes = ByteArray(65) { it.toByte() }
        val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { MlKem768.PrivateKey.fromSeed(bytes) } }

        assertEquals(1, heap.byteArrays(65).count { it == bytes.toList() }, "arrays with the seed, one of them the caller's")
    }

    /**
     * The arrays that every call of [first] left and no call of [second], and the other way round.
     *
     * The calls alternate, because the JVM has arrays of its own, such as the block of a SHA-1 in its
     * random source. One that stays the same over two calls of [first] is also there after the call
     * of [second] between them.
     */
    private fun arraysAfter(first: () -> Unit, second: () -> Unit): Pair<Set<List<Number>>, Set<List<Number>>> {
        val heaps = List(6) { arraysAfter(if (it % 2 == 0) first else second) }
        val (ofFirst, ofSecond) = heaps.withIndex().partition { it.index % 2 == 0 }.toList().map { calls -> calls.map { it.value } }
        fun onlyIn(all: List<Set<List<Number>>>, none: List<Set<List<Number>>>) =
            all.reduce(Set<List<Number>>::intersect) - none.reduce(Set<List<Number>>::union)
        return onlyIn(ofFirst, ofSecond) to onlyIn(ofSecond, ofFirst)
    }

    /** The arrays with a number other than 0 after [function] that have the size of an array with a secret. */
    private fun arraysAfter(function: () -> Unit): Set<List<Number>> {
        val heap = HeapDump.after(function)
        // one polynomial, half a vector and a vector
        val numbers = listOf(256, 384, 768).flatMap { size ->
            val arrays = heap.intArrays(size)
            // Without this line, the test would also pass when the arrays had another size.
            assertTrue(arrays.any { array -> array.all { it == 0 } }, "the heap holds an array of $size zeros")
            arrays
        }
        // A message or a shared secret, the input of a noise polynomial, a digest of SHA3-512, the bytes
        // of a noise polynomial, a ciphertext, and the blocks of SHA3-512 and SHAKE256.
        val bytes = listOf(32, 33, 64, 128, 1088, 72, 136).flatMap(heap::byteArrays)
        return (numbers + bytes).filter { array -> array.any { it.toInt() != 0 } }.toSet()
    }
}
