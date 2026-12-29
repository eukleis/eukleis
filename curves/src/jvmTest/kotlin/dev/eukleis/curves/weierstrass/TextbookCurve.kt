package dev.eukleis.curves.weierstrass

import java.math.BigInteger

/**
 * The curve y² = x³ + a·x + b mod p with the base point [base] of order [n], and the addition of
 * its points as textbooks give it: with a slope, and one case for each kind of operands.
 *
 * It shares neither formulas nor numbers with the code under test.
 */
internal class TextbookCurve(
    private val p: BigInteger,
    private val a: BigInteger,
    private val b: BigInteger,
    val n: BigInteger,
    val base: TextbookPoint,
) {
    init {
        check(has(base))
    }

    fun has(point: TextbookPoint): Boolean =
        (point.y * point.y - (point.x.pow(3) + a * point.x + b)).mod(p).signum() == 0

    /** null is the identity. */
    fun negative(point: TextbookPoint?): TextbookPoint? = point?.copy(y = point.y.negate().mod(p))

    /** null is the identity. */
    fun sum(first: TextbookPoint?, second: TextbookPoint?): TextbookPoint? {
        if (first == null) return second
        if (second == null) return first
        if (first == negative(second)) return null

        val slope = if (first == second) {
            (BigInteger.valueOf(3) * first.x * first.x + a) * (BigInteger.TWO * first.y).modInverse(p)
        } else {
            (second.y - first.y) * (second.x - first.x).modInverse(p)
        }
        val x = (slope * slope - first.x - second.x).mod(p)
        return TextbookPoint(x, (slope * (first.x - x) - first.y).mod(p))
    }

    /** null is the identity. */
    fun multiple(k: BigInteger, point: TextbookPoint?): TextbookPoint? {
        var result: TextbookPoint? = null
        for (bit in k.bitLength() - 1 downTo 0) {
            result = sum(result, result)
            if (k.testBit(bit)) result = sum(result, point)
        }
        return result
    }
}

internal data class TextbookPoint(val x: BigInteger, val y: BigInteger)
