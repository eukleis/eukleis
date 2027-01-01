package dev.eukleis.curves.edwards

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.curve25519.Edwards25519
import dev.eukleis.curves.curve25519.FieldElement
import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Compares the points of edwards25519 with [TextbookEdwardsCurve], on far more points and scalars than the
 * vector files have.
 */
class EdwardsCurveJdkCrossCheckTest {
    private val curve = Edwards25519
    private val textbook = TextbookEdwardsCurve

    // A fixed seed, so that a failure comes back on the next run.
    private val random = Random(8)

    // Each result is an operand of later steps, so the operands have many different z. With only
    // five points, equal and opposite operands and the identity are common.
    @Test
    fun longSequencesOfSumsMatch() {
        val arithmetic = PointArithmetic(curve)
        val points = List(5) { curve.newBasePoint() }
        val expected = MutableList(points.size) { textbook.base }
        var identities = 0

        repeat(20_000) { step ->
            val (to, p, q) = List(3) { random.nextInt(points.size) }
            when (random.nextInt(10)) {
                0, 1, 2 -> {
                    arithmetic.add(points[to], points[p], points[q])
                    expected[to] = textbook.sum(expected[p], expected[q])
                }
                3, 4 -> {
                    val affine = curve.newPoint()
                    affine.setTo(points[q])
                    affine.normalize()
                    val prepared = curve.newPreparedPoint()
                    curve.prepare(prepared, affine)
                    arithmetic.add(points[to], points[p], prepared)
                    expected[to] = textbook.sum(expected[p], expected[q])
                }
                5, 6 -> {
                    arithmetic.double(points[to], points[p])
                    expected[to] = textbook.sum(expected[p], expected[p])
                }
                7 -> {
                    points[to].setToNegation(points[p])
                    expected[to] = textbook.negative(expected[p])
                }
                // Without these two steps, all points are the identity at some time, and stay it.
                8 -> {
                    points[to].setTo(curve.newBasePoint())
                    expected[to] = textbook.base
                }
                9 -> {
                    points[to].setTo(pointOf(textbook.pointOfOrder8))
                    expected[to] = textbook.pointOfOrder8
                }
            }
            assertEquals(expected[to], valueOf(points[to]), "step $step")
            assertEquals(if (expected[to] == textbook.identity) 1 else 0, points[to].isIdentity(), "step $step is the identity")
            if (expected[to] == textbook.identity) identities++
        }
        assertTrue(identities in 1..2_000, "$identities results are the identity")
    }

    @Test
    fun multiplesOfTheBasePointMatch() {
        repeat(400) {
            val k = randomNumber().clearBit(255)

            assertEquals(textbook.multiple(k, textbook.base), valueOf(curve.multiplyBase(bytesOf(k))), "${k.toString(16)}·B")
        }
    }

    @Test
    fun sumsOfTwoMultiplesMatch() {
        repeat(400) {
            val k = randomNumber().mod(textbook.n)
            val smallOrder = textbook.multiple(random.nextInt(8).toBigInteger(), textbook.pointOfOrder8)
            val p = textbook.sum(textbook.multiple(k, textbook.base), smallOrder)
            val b = randomNumber().mod(textbook.n)
            // One in eight sums is a point of small order, and one in eight is a double or close to it.
            val a = when (random.nextInt(8)) {
                0 -> (-b * k).mod(textbook.n)
                1 -> (b * k).mod(textbook.n)
                else -> randomNumber().mod(textbook.n)
            }

            assertEquals(
                textbook.sum(textbook.multiple(a, textbook.base), textbook.multiple(b, p)),
                valueOf(curve.multiplyAndAddVariableTime(bytesOf(a), bytesOf(b), pointOf(p))),
                "${a.toString(16)}·B + ${b.toString(16)}·$p",
            )
        }
    }

    // About half of all numbers are the y of a point.
    @Test
    fun encodingsMatch() {
        repeat(5_000) {
            val bytes = random.nextBytes(32)
            val number = BigInteger(1, bytes.reversedArray())
            val isOdd = number.testBit(255)
            val expected = textbook.pointOf(number.clearBit(255), isOdd)
            val decoded = curve.decodePoint(bytes)

            assertEquals(expected, decoded?.let { result -> valueOf(result.point) }, bytesToHex(bytes))
            if (decoded != null) {
                // The other encodings are too rare to come up here. The vector file has them.
                assertTrue(decoded.isCanonical, bytesToHex(bytes))
                assertEquals(bytesToHex(bytes), bytesToHex(encodePoint(decoded.point)))
            }
        }
    }

    /** A number of 256 bits with many of the digits where a carry starts, ends or goes on. */
    private fun randomNumber(): BigInteger {
        val digits = if (random.nextBoolean()) "0789f" else "0123456789abcdef"
        return BigInteger(String(CharArray(64) { digits.random(random) }), 16)
    }

    private fun pointOf(point: TextbookEdwardsPoint): Point<FieldElement> {
        val (x, y) = listOf(point.x, point.y).map { checkNotNull(FieldElement.fromBytes(bytesOf(it))) }
        return curve.newPoint().also { it.setToAffine(x, y) }
    }

    /** It leaves [point] as it is. */
    private fun valueOf(point: Point<FieldElement>): TextbookEdwardsPoint {
        val copy = curve.newPoint()
        copy.setTo(point)
        copy.normalize()
        return TextbookEdwardsPoint(BigInteger(1, copy.x.toBytes()), BigInteger(1, copy.y.toBytes()))
    }

    private fun bytesOf(number: BigInteger): ByteArray {
        val bytes = number.toByteArray().dropWhile { it == 0.toByte() }
        return ByteArray(32 - bytes.size) + bytes
    }
}
