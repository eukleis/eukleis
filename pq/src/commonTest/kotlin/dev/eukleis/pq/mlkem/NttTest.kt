package dev.eukleis.pq.mlkem

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Compares the transforms and the products with the formulas of section 4.3 of FIPS 203, and the sizes
 * of the results with the KDoc. The next function relies on these sizes, so that no number overflows.
 */
class NttTest {
    private val random = Random(3329)

    private fun assertSizes(largest: Int, numbers: IntArray) {
        val found = numbers.maxOf { abs(it) }
        assertTrue(found <= largest, "a number has the size $found, and $largest is the largest one")
    }

    /** Random numbers, and the largest and smallest ones in several places. */
    private fun polynomials(largest: Int): List<IntArray> = buildList {
        repeat(20) { add(IntArray(256) { random.nextInt(-largest, largest + 1) }) }
        add(IntArray(256) { largest })
        add(IntArray(256) { -largest })
        add(IntArray(256) { if (it % 2 == 0) largest else -largest })
        add(IntArray(256) { if (it < 128) largest else -largest })
        repeat(20) { add(IntArray(256) { if (random.nextBoolean()) largest else -largest }) }
        for (place in listOf(0, 1, 2, 127, 128, 255)) add(IntArray(256) { if (it == place) 1 else 0 })
    }

    @Test
    fun theTransformGivesTheRemaindersByTheSmallPolynomials() {
        for (polynomial in polynomials(largest = Q)) {
            val transform = polynomial.copyOf()
            ntt(transform)

            assertEquals(textbookNtt(polynomial), transform.map { it.mod(Q) })
            assertSizes(17_000, transform)
        }
    }

    // With equal numbers, the sums double in each round.
    @Test
    fun theInverseTransformTakesTheLargestNumbers() {
        for (transform in polynomials(largest = 8_500)) {
            val polynomial = transform.copyOf()
            inverseNtt(polynomial)

            assertEquals(textbookInverseNtt(transform).map { it * (65536 % Q) % Q }, polynomial.map { it.mod(Q) })
            assertSizes(26_000, polynomial)
        }
    }

    @Test
    fun theTransformTakesEachPolynomialOnItsOwn() {
        val polynomials = List(4) { IntArray(256) { random.nextInt(Q) } }
        val numbers = IntArray(4 * 256) { polynomials[it / 256][it % 256] }
        ntt(numbers)

        assertEquals(polynomials.flatMap(::textbookNtt), numbers.map { it.mod(Q) })
    }

    // innerProduct divides by 2^16, and inverseNtt multiplies by it.
    @Test
    fun theInverseTransformOfAProductIsTheProductOfThePolynomials() {
        val polynomials = polynomials(largest = Q - 1)
        for ((first, second) in polynomials.zip(polynomials.shuffled(random))) {
            val transform = first.copyOf()
            ntt(transform)
            val factor = NttVector(1)
            second.copyInto(factor.numbers)
            factor.transform()
            val product = IntArray(256)
            innerProduct(ShortArray(256) { transform[it].mod(Q).toShort() }, 0, 256, factor, product)
            inverseNtt(product)

            assertEquals(textbookProduct(first, second), product.map { it.mod(Q) })
        }
    }

    // The sums are the largest with four polynomials, in ML-KEM-1024. A sum that does not fit in an
    // Int would give a wrong remainder.
    @Test
    fun anInnerProductIsTheSumOfTheProducts() {
        val polynomials = polynomials(largest = Q - 1)
        repeat(50) {
            val seconds = List(4) { polynomials.random(random) }
            val factors = NttVector(4)
            for ((index, second) in seconds.withIndex()) second.copyInto(factors.numbers, index * 256)
            factors.transform()
            // The transforms of the other factors, which are public or a key. The largest numbers
            // come up more often here than in the transform of a polynomial.
            val firsts = ShortArray(4 * 256) { (if (random.nextInt(4) == 0) random.nextInt(Q) else Q - 1).toShort() }
            val result = IntArray(256)
            innerProduct(firsts, 0, 256, factors, result)
            assertSizes(8_500, result)
            inverseNtt(result)

            val expected = firsts.toList().chunked(256)
                .map { transform -> textbookInverseNtt(IntArray(256) { index -> transform[index].toInt() }) }
                .zip(seconds, ::textbookProduct)
                .reduce { a, b -> a.zip(b) { x, y -> (x + y) % Q } }
            assertEquals(expected, result.map { number -> number.mod(Q) })
        }
    }

    @Test
    fun anInnerProductReadsTheFirstFactorsWithItsStep() {
        val factors = NttVector(2)
        factors.numbers[0] = 1
        factors.numbers[256] = 1
        factors.transform()
        // A matrix of 2 rows and 2 columns. Each polynomial is a number of its own.
        val matrix = ShortArray(1024) { if (it % 2 == 0) listOf<Short>(1, 10, 100, 1000)[it / 256] else 0 }
        fun sum(start: Int, step: Int): Int {
            val result = IntArray(256)
            innerProduct(matrix, start, step, factors, result)
            inverseNtt(result)
            assertEquals(List(255) { 0 }, result.drop(1).map { it.mod(Q) })
            return result[0].mod(Q)
        }

        assertEquals(11, sum(start = 0, step = 256), "the first row")
        assertEquals(1100, sum(start = 512, step = 256), "the second row")
        assertEquals(101, sum(start = 0, step = 512), "the first column")
        assertEquals(1010, sum(start = 256, step = 512), "the second column")
    }
}

/** 17, a 256th root of 1 mod q, to the power [exponent]. */
private fun powerOfZeta(exponent: Int): Int = (0 until exponent).fold(1) { power, _ -> power * 17 % Q }

private fun reverse7Bits(number: Int): Int = (0 until 7).sumOf { ((number shr it) and 1) shl (6 - it) }

/** The squares γ of section 4.3.1: pair i of a transform is the remainder by X² - γ(i). */
private val gammas = List(128) { powerOfZeta(2 * reverse7Bits(it) + 1) }

/** The remainders of [polynomial] by each X² - γ: X² becomes γ. */
private fun textbookNtt(polynomial: IntArray): List<Int> =
    gammas.flatMap { gamma ->
        listOf(0, 1).map { part -> (254 + part downTo part step 2).fold(0) { sum, index -> (sum * gamma + polynomial[index]).mod(Q) } }
    }

/** The polynomial with the remainders [transform]. The inverse of a sum over a group is a sum too. */
private fun textbookInverseNtt(transform: IntArray): IntArray {
    val inverseOf128 = 3303
    val powers = gammas.map { gamma ->
        // γ^-1 is γ^255, because γ has the order 256.
        val inverse = (0 until 255).fold(1) { power, _ -> power * gamma % Q }
        (1 until 128).runningFold(1) { power, _ -> power * inverse % Q }
    }
    return IntArray(256) { index ->
        val sum = (0 until 128).fold(0) { sum, pair -> (sum + transform[2 * pair + index % 2].mod(Q) * powers[pair][index / 2]) % Q }
        sum * inverseOf128 % Q
    }
}

/** The product of two polynomials, where X^256 is -1. */
private fun textbookProduct(first: IntArray, second: IntArray): List<Int> {
    val product = IntArray(256)
    for ((i, a) in first.withIndex()) {
        for ((j, b) in second.withIndex()) {
            val sign = if (i + j < 256) 1 else -1
            product[(i + j) % 256] = (product[(i + j) % 256] + sign * a * b).mod(Q)
        }
    }
    return product.toList()
}
