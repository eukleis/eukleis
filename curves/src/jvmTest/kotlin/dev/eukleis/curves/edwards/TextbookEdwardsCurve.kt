package dev.eukleis.curves.edwards

import java.math.BigInteger
import java.math.BigInteger.ONE
import java.math.BigInteger.TWO
import java.math.BigInteger.ZERO

/**
 * The curve edwards25519 and the addition of its points as RFC 8032 defines it, with the affine
 * coordinates x and y and two divisions.
 *
 * It shares neither formulas nor numbers with the code under test.
 */
internal object TextbookEdwardsCurve {
    val p: BigInteger = TWO.pow(255) - 19.toBigInteger()

    /** The order of the base point. */
    val n: BigInteger = TWO.pow(252) + BigInteger("27742317777372353535851937790883648493")

    private val d = (-121665).toBigInteger() * 121666.toBigInteger().modInverse(p)
    private val rootOfMinusOne = TWO.modPow((p - ONE) / 4.toBigInteger(), p)

    val identity = TextbookEdwardsPoint(ZERO, ONE)
    val base = checkNotNull(pointOf(4.toBigInteger() * 5.toBigInteger().modInverse(p), isOdd = false))

    /** A point of order 8: n times a point of the whole curve. */
    val pointOfOrder8: TextbookEdwardsPoint = generateSequence(TWO) { it + ONE }
        .mapNotNull { y -> pointOf(y, isOdd = false)?.let { multiple(n, it) } }
        .first { multiple(4.toBigInteger(), it) != identity }

    init {
        check(multiple(n, base) == identity && multiple(8.toBigInteger(), pointOfOrder8) == identity)
    }

    fun negative(point: TextbookEdwardsPoint) = point.copy(x = point.x.negate().mod(p))

    fun sum(first: TextbookEdwardsPoint, second: TextbookEdwardsPoint): TextbookEdwardsPoint {
        val product = d * first.x * second.x * first.y * second.y
        return TextbookEdwardsPoint(
            ((first.x * second.y + second.x * first.y) * (ONE + product).modInverse(p)).mod(p),
            ((first.y * second.y + first.x * second.x) * (ONE - product).modInverse(p)).mod(p),
        )
    }

    fun multiple(k: BigInteger, point: TextbookEdwardsPoint): TextbookEdwardsPoint {
        var result = identity
        for (bit in k.bitLength() - 1 downTo 0) {
            result = sum(result, result)
            if (k.testBit(bit)) result = sum(result, point)
        }
        return result
    }

    /** The point with the coordinate [y] mod p, or null when there is none. x = 0 ignores [isOdd]. */
    fun pointOf(y: BigInteger, isOdd: Boolean): TextbookEdwardsPoint? {
        val x = rootOf((y * y - ONE) * (d * y * y + ONE).modInverse(p)) ?: return null
        return TextbookEdwardsPoint(if (x.testBit(0) == isOdd) x else x.negate().mod(p), y.mod(p))
    }

    /** A square root of [number] mod p, or null when there is none. */
    fun rootOf(number: BigInteger): BigInteger? {
        val root = number.modPow((p + 3.toBigInteger()) / 8.toBigInteger(), p)
        return listOf(root, (root * rootOfMinusOne).mod(p)).find { (it * it - number).mod(p).signum() == 0 }
    }
}

internal data class TextbookEdwardsPoint(val x: BigInteger, val y: BigInteger)
