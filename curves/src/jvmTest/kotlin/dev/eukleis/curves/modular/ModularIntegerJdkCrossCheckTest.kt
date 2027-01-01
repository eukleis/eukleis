package dev.eukleis.curves.modular

import dev.eukleis.core.bytesToHex
import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Compares every operation of a [ModularInteger] with [BigInteger], on far more numbers than the
 * vector files have. Each class of such numbers has a test class that extends this one.
 *
 * @param shift the number s for which the limbs hold x·2^s mod m
 */
internal abstract class ModularIntegerJdkCrossCheckTest<E : ModularInteger<E>>(
    protected val modulus: BigInteger,
    shift: Int = 260,
) {
    protected abstract fun zero(): E

    /** The number that 32 bytes hold, or null when it is not below the modulus. */
    protected abstract fun fromBytes(bytes: ByteArray): E?

    // A fixed seed, so that a failure comes back on the next run.
    protected val random = Random(7)

    private val inverseOfScale = BigInteger.ONE.shiftLeft(shift).modInverse(modulus)

    /** How many multiples of m, with 0, the limbs can hold: those below 2^256 + 2^254. */
    private val multiples = (BigInteger.valueOf(5).shiftLeft(254) / modulus).toLong() + 1

    @Test
    fun numbersFromBytesMatch() {
        val one = BigInteger.ONE
        val edges = listOf(BigInteger.ZERO, one, modulus - one, modulus, modulus + one, one.shiftLeft(256) - one)

        for (number in edges + List(20_000) { BigInteger(1, random.nextBytes(32)) }) {
            val read = fromBytes(bytesOf(number))

            assertEquals(number < modulus, read != null, "whether ${number.toString(16)} is accepted")
            if (read != null) assertSameNumber(number, read) { "the number" }
        }
    }

    @Test
    fun operationsOnAnyLimbsMatch() {
        val result = zero()

        repeat(50_000) {
            val a = withRandomLimbs()
            val b = withRandomLimbs()
            val x = valueOf(a)
            val y = valueOf(b)

            result.setToSum(a, b)
            assertSameNumber(x + y, result) { "${text(a)} + ${text(b)}" }
            result.setToDifference(a, b)
            assertSameNumber(x - y, result) { "${text(a)} - ${text(b)}" }
            result.setToNegation(a)
            assertSameNumber(-x, result) { "-${text(a)}" }
            result.setToProduct(a, b)
            assertSameNumber(x * y, result) { "${text(a)} * ${text(b)}" }
            result.setToSquare(a)
            assertSameNumber(x * x, result) { "${text(a)} squared" }
            val factor = random.nextInt(0x20001)
            result.setToLargeMultiple(a, factor)
            assertSameNumber(x * BigInteger.valueOf(factor.toLong()), result) { "$factor * ${text(a)}" }
            assertEquals(if (x == y) 1 else 0, a.isEqualTo(b)) { "${text(a)} equals ${text(b)}" }
            assertEquals(if (x.signum() == 0) 1 else 0, a.isZero()) { "${text(a)} is zero" }
            assertEquals(if (x.testBit(0)) 1 else 0, a.isOdd()) { "${text(a)} is odd" }
        }
    }

    @Test
    fun inversesOfAnyLimbsMatch() {
        val result = zero()

        repeat(2_000) {
            val a = withRandomLimbs()
            val x = valueOf(a)
            result.setToInverse(a)

            val inverse = if (x.signum() == 0) x else x.modInverse(modulus)
            assertSameNumber(inverse, result) { "1/${text(a)}" }
        }
    }

    // Each result is an operand of later operations, as in the formulas for points.
    @Test
    fun longSequencesOfOperationsMatch() {
        val numbers = List(6) { withRandomLimbs() }
        val expected = numbers.map(::valueOf).toMutableList()
        var zeros = 0

        repeat(200_000) { step ->
            val (to, a, b) = List(3) { random.nextInt(numbers.size) }
            when (random.nextInt(6)) {
                0 -> {
                    numbers[to].setToSum(numbers[a], numbers[b])
                    expected[to] = expected[a] + expected[b]
                }
                1 -> {
                    numbers[to].setToDifference(numbers[a], numbers[b])
                    expected[to] = expected[a] - expected[b]
                }
                2 -> {
                    numbers[to].setToNegation(numbers[a])
                    expected[to] = -expected[a]
                }
                3 -> {
                    numbers[to].setToProduct(numbers[a], numbers[b])
                    expected[to] = expected[a] * expected[b]
                }
                4 -> {
                    numbers[to].setToSquare(numbers[a])
                    expected[to] = expected[a] * expected[a]
                }
                // Without this step, all numbers are 0 at some time, and stay it.
                5 -> {
                    numbers[to].setTo(withRandomLimbs())
                    expected[to] = valueOf(numbers[to])
                }
            }
            expected[to] = expected[to].mod(modulus)
            assertSameNumber(expected[to], numbers[to]) { "step $step" }
            if (expected[to].signum() == 0) zeros++
        }
        assertTrue(zeros in 1..50_000, "$zeros results are 0")
    }

    /** The number that the limbs of [number] stand for, computed without any function of [ModularInteger]. */
    protected fun valueOf(number: E): BigInteger = (limbValue(number) * inverseOfScale).mod(modulus)

    protected fun assertSameNumber(expected: BigInteger, actual: E, message: () -> String) {
        val reduced = expected.mod(modulus)
        assertEquals(reduced, valueOf(actual), message)
        assertEquals(bytesToHex(bytesOf(reduced)), bytesToHex(actual.toBytes()), message)
        assertTrue(actual.limbs.withIndex().all { (index, limb) -> limb in 0..LARGEST_LIMBS[index] }) {
            "${message()} has the limbs ${text(actual)}"
        }
    }

    /**
     * A number whose limbs are each 0, the largest that the KDoc allows or random. So long carries
     * and numbers near the bounds are common. One in eight numbers is within 2 of a multiple of m.
     */
    protected fun withRandomLimbs(): E {
        val number = zero()
        if (random.nextInt(8) == 0) {
            val near = modulus * BigInteger.valueOf(random.nextLong(multiples)) + BigInteger.valueOf(random.nextLong(-2, 3))
            val value = near.max(BigInteger.ZERO)
            for (index in 0..8) number.limbs[index] = value.shiftRight(26 * index).toInt() and 0x3ffffff
            number.limbs[9] = value.shiftRight(234).toInt()
        } else {
            for (index in 0..9) {
                number.limbs[index] = when (random.nextInt(3)) {
                    0 -> 0
                    1 -> LARGEST_LIMBS[index]
                    else -> random.nextInt(LARGEST_LIMBS[index] + 1)
                }
            }
        }
        return number
    }

    protected fun text(number: E): String = number.limbs.joinToString(" ", "[", "]") { it.toString(16) }

    private fun limbValue(number: E): BigInteger =
        number.limbs.foldRight(BigInteger.ZERO) { limb, higher -> higher.shiftLeft(26) + BigInteger.valueOf(limb.toLong()) }

    private fun bytesOf(number: BigInteger): ByteArray {
        val bytes = number.toByteArray().dropWhile { it == 0.toByte() }
        return ByteArray(32 - bytes.size) + bytes
    }

    // The messages hold whole numbers. Making them only on a failure keeps the test fast.
    private fun assertEquals(expected: Any, actual: Any, message: () -> String) {
        if (expected != actual) assertEquals(expected, actual, message())
    }

    private fun assertTrue(condition: Boolean, message: () -> String) {
        if (!condition) assertTrue(false, message())
    }

    private companion object {
        /** The bounds that the KDoc of [ModularInteger.limbs] gives. */
        val LARGEST_LIMBS = List(9) { 0x400000f } + 0x4fffff
    }
}
