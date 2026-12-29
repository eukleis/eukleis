package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger
import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Compares the points of a [WeierstrassCurve] with [TextbookCurve], on far more points and scalars
 * than the vector files have. Each curve has a test class that extends this one.
 */
internal abstract class WeierstrassCurveJdkCrossCheckTest<E : ModularInteger<E>, S : ModularInteger<S>>(
    private val curve: WeierstrassCurve<E, S>,
    private val textbook: TextbookCurve,
) {
    protected abstract fun scalar(bytes: ByteArray): S

    // A fixed seed, so that a failure comes back on the next run.
    private val random = Random(8)

    // Each result is an operand of later steps, so the operands have many different z. With only
    // five points, equal and opposite operands and the identity are common.
    @Test
    fun longSequencesOfSumsMatch() {
        val arithmetic = curve.newArithmetic()
        val points = List(5) { curve.newBasePoint() }
        val expected = MutableList<TextbookPoint?>(points.size) { textbook.base }
        var identities = 0

        repeat(20_000) { step ->
            val (to, p, q) = List(3) { random.nextInt(points.size) }
            when (random.nextInt(9)) {
                0, 1, 2 -> {
                    arithmetic.add(points[to], points[p], points[q])
                    expected[to] = textbook.sum(expected[p], expected[q])
                }
                3, 4 -> {
                    val affine = curve.newPoint()
                    affine.setTo(points[q])
                    if (affine.normalize() == 1) {
                        arithmetic.addAffine(points[to], points[p], affine.x, affine.y)
                        expected[to] = textbook.sum(expected[p], expected[q])
                    }
                }
                5, 6 -> {
                    arithmetic.double(points[to], points[p])
                    expected[to] = textbook.sum(expected[p], expected[p])
                }
                7 -> {
                    points[to].setTo(points[p])
                    points[to].y.setToNegation(points[to].y)
                    expected[to] = textbook.negative(expected[p])
                }
                // Without this step, all points are the identity at some time, and stay it.
                8 -> {
                    points[to].setTo(curve.newBasePoint())
                    expected[to] = textbook.base
                }
            }
            assertEquals(expected[to], valueOf(points[to]), "step $step")
            if (expected[to] == null) identities++
        }
        assertTrue(identities in 1..2_000, "$identities results are the identity")
    }

    @Test
    fun multiplesMatch() {
        var point = curve.newBasePoint()
        var expected: TextbookPoint? = textbook.base

        repeat(400) {
            val k = randomScalar()

            assertEquals(textbook.multiple(k, textbook.base), valueOf(curve.multiplyBase(scalar(bytesOf(k)))), "${k.toString(16)}·G")
            // Each product is the point of the next step.
            val text = "${k.toString(16)}·$expected"
            point = curve.multiply(scalar(bytesOf(k)), point)
            expected = textbook.multiple(k, expected)
            assertEquals(expected, valueOf(point), text)
            if (expected == null) {
                point = curve.newBasePoint()
                expected = textbook.base
            }
        }
    }

    @Test
    fun sumsOfTwoMultiplesMatch() {
        repeat(400) {
            val k = randomScalar()
            val p = curve.multiplyBase(scalar(bytesOf(k)))
            val b = randomScalar()
            // One in eight sums is the identity, and one in eight is a double.
            val a = when (random.nextInt(8)) {
                0 -> (-b * k).mod(textbook.n)
                1 -> (b * k).mod(textbook.n)
                else -> randomScalar()
            }
            val expected = textbook.multiple((a + b * k).mod(textbook.n), textbook.base)

            assertEquals(
                expected,
                valueOf(curve.multiplyAndAddVariableTime(scalar(bytesOf(a)), scalar(bytesOf(b)), p)),
                "${a.toString(16)}·G + ${b.toString(16)}·${k.toString(16)}·G",
            )
        }
    }

    /** A scalar with many of the digits where a carry starts, ends or goes on. */
    private fun randomScalar(): BigInteger {
        val digits = if (random.nextBoolean()) "0789f" else "0123456789abcdef"
        return BigInteger(String(CharArray(64) { digits.random(random) }), 16).mod(textbook.n)
    }

    /** null for the identity. It leaves [point] as it is. */
    private fun valueOf(point: Point<E>): TextbookPoint? {
        val copy = curve.newPoint()
        copy.setTo(point)
        return if (copy.normalize() == 0) null else TextbookPoint(BigInteger(1, copy.x.toBytes()), BigInteger(1, copy.y.toBytes()))
    }

    private fun bytesOf(number: BigInteger): ByteArray {
        val bytes = number.toByteArray().dropWhile { it == 0.toByte() }
        return ByteArray(32 - bytes.size) + bytes
    }
}
