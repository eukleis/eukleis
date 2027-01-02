package dev.eukleis.pq.mlkem

import dev.eukleis.hashes.shake128
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class SamplingTest {
    // Algorithm 8 of FIPS 203: each number is the sum of eta bits minus the sum of the next eta bits.
    @Test
    fun noiseIsTheDifferenceOfTwoSumsOfBits() {
        val random = Random(8)
        for (eta in listOf(2, 3)) {
            val inputs = List(20) { random.nextBytes(64 * eta) } + ByteArray(64 * eta) { -1 } + ByteArray(64 * eta) { 0x55 }
            for (bytes in inputs) {
                fun bit(index: Int) = (bytes[index / 8].toInt() shr (index % 8)) and 1
                val expected = List(256) { number ->
                    val start = 2 * number * eta
                    (0 until eta).sumOf { bit(start + it) } - (0 until eta).sumOf { bit(start + eta + it) }
                }

                val numbers = IntArray(256 + 2) { 99 }
                setToNoise(eta, bytes, numbers, 1)

                assertEquals(listOf(99) + expected + 99, numbers.toList(), "eta = $eta")
            }
        }
    }

    // Algorithm 7 of FIPS 203, which reads three bytes at a time and skips numbers of q or more. Most
    // seeds need three blocks of SHAKE128, and some need four.
    @Test
    fun uniformNumbersAreThoseOfTheOutputBelowQ() {
        var blocks = 0
        for (seed in 0 until 200) {
            val input = ByteArray(34) { (seed * it).toByte() }
            val output = shake128(input, 2000)
            val candidates = (0 until 2000 / 3).flatMap { triple ->
                val (b0, b1, b2) = List(3) { output[3 * triple + it].toInt() and 255 }
                listOf(b0 + 256 * (b1 % 16), b1 / 16 + 16 * b2)
            }
            val accepted = candidates.withIndex().filter { it.value < Q }.take(256)
            blocks = maxOf(blocks, accepted.last().index * 3 / 2 / 168 + 1)

            val numbers = ShortArray(256 + 2) { 99 }
            sampleUniformVariableTime(input, numbers, 1)

            assertContentEquals(listOf(99) + accepted.map { it.value } + 99, numbers.map { it.toInt() }, "seed $seed")
        }
        assertEquals(4, blocks, "the largest number of blocks that a seed needed")
    }
}
