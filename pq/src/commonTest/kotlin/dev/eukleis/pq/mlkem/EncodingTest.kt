package dev.eukleis.pq.mlkem

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EncodingTest {
    private val random = Random(203)

    // The bits that ML-KEM compresses to: 1 for the message, and 4, 5, 10 and 11 for ciphertexts.
    private val sizes = listOf(1, 4, 5, 10, 11)

    // round(2^bits / q · x) mod 2^bits. q is odd, so no quotient lies halfway between two integers.
    @Test
    fun compressionRoundsEveryNumber() {
        for (bits in sizes) {
            for (x in 0 until Q) {
                assertEquals((2 * (x shl bits) + Q) / (2 * Q) % (1 shl bits), compress(x, bits), "$x to $bits bits")
            }
        }
    }

    // round(q / 2^bits · y), where a half rounds up
    @Test
    fun decompressionRoundsEveryNumber() {
        for (bits in sizes) {
            for (y in 0 until (1 shl bits)) {
                assertEquals((2 * y * Q + (1 shl bits)) / (2 shl bits), decompress(y, bits), "$y from $bits bits")
            }
        }
    }

    @Test
    fun theEncodingHasTheLowestBitFirst() {
        for (bits in sizes + 12) {
            val numbers = IntArray(256) { random.nextInt(1 shl bits) }
            // ByteEncode of FIPS 203: the bits of each number in order, and eight of them in a byte
            val textbook = numbers.flatMap { number -> List(bits) { (number shr it) and 1 } }
                .chunked(8) { byte -> byte.foldIndexed(0) { index, sum, bit -> sum or (bit shl index) }.toByte() }

            val bytes = ByteArray(32 * bits + 4) { 99 }
            encode(bits, bytes, 2) { numbers[it] }

            assertEquals(listOf<Byte>(99, 99) + textbook + listOf<Byte>(99, 99), bytes.toList(), "$bits bits")

            val decoded = IntArray(256)
            decode(bits, bytes, 2) { index, number -> decoded[index] = number }
            assertEquals(numbers.toList(), decoded.toList(), "$bits bits")
        }
    }

    @Test
    fun aCanonicalPolynomialHasOnlyNumbersBelowQ() {
        val bytes = ByteArray(384)
        val polynomial = ShortArray(256 + 2)
        for (place in listOf(0, 1, 127, 254, 255)) {
            for (number in listOf(0, Q - 1, Q, Q + 1, 4095)) {
                encode(12, bytes, 0) { if (it == place) number else Q - 1 }
                val isCanonical = decodeCanonical(bytes, 0, polynomial, 1)

                if (number < Q) assertTrue(isCanonical, "$number at $place") else assertFalse(isCanonical, "$number at $place")
            }
        }
        encode(12, bytes, 0) { it }
        decodeCanonical(bytes, 0, polynomial, 1)
        assertEquals(listOf<Short>(0) + List(256) { it.toShort() } + listOf<Short>(0), polynomial.toList())
    }
}
