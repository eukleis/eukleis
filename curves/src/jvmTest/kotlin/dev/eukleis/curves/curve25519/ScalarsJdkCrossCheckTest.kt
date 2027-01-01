package dev.eukleis.curves.curve25519

import dev.eukleis.core.bytesToHex
import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Compares [Scalars] with [BigInteger], on far more numbers than the vector file has. */
class ScalarsJdkCrossCheckTest {
    private val n = BigInteger.TWO.pow(252) + BigInteger("27742317777372353535851937790883648493")

    // A fixed seed, so that a failure comes back on the next run.
    private val random = Random(9)

    @Test
    fun remaindersMatch() {
        repeat(50_000) {
            val number = randomNumber(bytes = 64)
            assertEquals(textOf(number.mod(n)), bytesToHex(Scalars.remainder(bytesOf(number, 64))), number.toString(16))
        }
    }

    @Test
    fun productsWithASummandMatch() {
        repeat(50_000) {
            val (a, b) = List(2) { randomNumber(bytes = 32) }
            val c = randomNumber(bytes = 32).mod(n)
            val result = Scalars.multiplyAndAdd(bytesOf(a, 32), bytesOf(b, 32), bytesOf(c, 32))

            assertEquals(textOf((a * b + c).mod(n)), bytesToHex(result), "${a.toString(16)} * ${b.toString(16)} + ${c.toString(16)}")
        }
    }

    @Test
    fun theComparisonWithTheOrderMatches() {
        repeat(50_000) {
            val number = randomNumber(bytes = 32)
            assertEquals(number < n, Scalars.isBelowOrder(bytesOf(number, 32)), number.toString(16))
        }
    }

    /**
     * A third of the numbers are within 2 of a multiple of n, and a third have many digits that are
     * 0 or f.
     */
    private fun randomNumber(bytes: Int): BigInteger = when (random.nextInt(3)) {
        0 -> {
            val largest = BigInteger.TWO.pow(8 * bytes) - BigInteger.ONE
            val multiple = BigInteger(1, random.nextBytes(bytes)).mod(largest / n + BigInteger.ONE) * n
            (multiple + random.nextLong(-2, 3).toBigInteger()).max(BigInteger.ZERO).min(largest)
        }
        1 -> BigInteger(String(CharArray(2 * bytes) { "0001fff8".random(random) }), 16)
        else -> BigInteger(1, random.nextBytes(bytes))
    }

    private fun textOf(number: BigInteger) = bytesToHex(bytesOf(number, 32))

    private fun bytesOf(number: BigInteger, size: Int): ByteArray {
        val bytes = number.toByteArray().dropWhile { it == 0.toByte() }
        return ByteArray(size - bytes.size) + bytes
    }
}
