package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.pointDoubleMultiples
import dev.eukleis.curves.pointMultiples
import dev.eukleis.curves.pointSums
import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.VectorFile
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The tests of what every [WeierstrassCurve] does. Each curve has a test class that extends this
 * one.
 *
 * The expected values come from Python: `src/commonTest/vectors/curve_points.py` writes them.
 *
 * @param name the name of the curve in the vector files
 */
internal abstract class WeierstrassCurveTest<E : ModularInteger<E>, S : ModularInteger<S>>(
    private val name: String,
    protected val curve: WeierstrassCurve<E, S>,
) {
    protected abstract fun fieldElement(bytes: ByteArray): E

    protected abstract fun scalar(bytes: ByteArray): S

    private val arithmetic = curve.newArithmetic()

    /** Runs [test] on the cases of this curve. */
    protected fun VectorFile.forEachCaseOfCurve(where: (VectorCase) -> Boolean = { true }, test: (VectorCase) -> Unit) {
        forEachCase({ it["curve"] == name && where(it) }, test)
    }

    /** The point that a vector file holds: "identity", or x and y after each other. */
    protected fun point(text: String): Point<E> {
        val point = curve.newPoint()
        if (text == IDENTITY) return point
        val bytes = hexToBytes(text)
        point.setToAffine(fieldElement(bytes.copyOfRange(0, 32)), fieldElement(bytes.copyOfRange(32, 64)))
        return point
    }

    /** The point in the form of the vector files. It leaves [point] as it is. */
    protected fun textOf(point: Point<E>): String {
        val copy = curve.newPoint()
        copy.setTo(point)
        return if (copy.normalize() == 0) IDENTITY else bytesToHex(copy.x.toBytes() + copy.y.toBytes())
    }

    /**
     * The same point with other x, y and z, as a sum has them. The identity gets another y.
     *
     * @param seed a number that decides which ones
     */
    private fun scaled(point: Point<E>, seed: Byte): Point<E> {
        val factor = fieldElement(ByteArray(32) { (seed + 7 * it).toByte() })
        val result = curve.newPoint()
        result.x.setToProduct(point.x, factor)
        result.y.setToProduct(point.y, factor)
        result.z.setToProduct(point.z, factor)
        return result
    }

    @Test
    fun aNewPointIsTheIdentity() {
        assertEquals(1, curve.newPoint().isIdentity())
        assertEquals(IDENTITY, textOf(curve.newPoint()))
    }

    @Test
    fun pointsKeepTheirCoordinates() {
        pointSums.forEachCaseOfCurve { case ->
            val p = point(case["p"])

            assertEquals(case["p"], textOf(p))
            assertEquals(case["p"], textOf(scaled(p, 1)), "with another z")
            assertEquals(if (case["p"] == IDENTITY) 1 else 0, scaled(p, 1).isIdentity(), "is the identity")
        }
    }

    @Test
    fun sumsMatch() {
        pointSums.forEachCaseOfCurve { case ->
            val p = point(case["p"])
            val q = point(case["q"])
            val result = curve.newPoint()

            for ((first, second) in listOf(p to q, scaled(p, 1) to scaled(q, 2), scaled(p, 3) to q, p to scaled(q, 4))) {
                arithmetic.add(result, first, second)
                assertEquals(case["sum"], textOf(result))
                assertEquals(case["p"], textOf(first), "the first operand")
                assertEquals(case["q"], textOf(second), "the second operand")
            }
        }
    }

    @Test
    fun sumsWithAffinePointsMatch() {
        pointSums.forEachCaseOfCurve({ it["q"] != IDENTITY }) { case ->
            val q = point(case["q"])
            val result = curve.newPoint()

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 5))) {
                arithmetic.addAffine(result, p, q.x, q.y)
                assertEquals(case["sum"], textOf(result))
                assertEquals(case["p"], textOf(p), "the first operand")
                assertEquals(case["q"], textOf(q), "the second operand")
            }
        }
    }

    @Test
    fun doublesMatch() {
        pointSums.forEachCaseOfCurve({ it["p"] == it["q"] }) { case ->
            val result = curve.newPoint()

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 6))) {
                arithmetic.double(result, p)
                assertEquals(case["sum"], textOf(result))
                assertEquals(case["p"], textOf(p), "the operand")
            }
        }
    }

    @Test
    fun aSumCanReplaceAnOperand() {
        pointSums.forEachCaseOfCurve { case ->
            val overP = scaled(point(case["p"]), 7)
            arithmetic.add(overP, overP, point(case["q"]))
            assertEquals(case["sum"], textOf(overP), "over the first operand")

            val overQ = scaled(point(case["q"]), 8)
            arithmetic.add(overQ, point(case["p"]), overQ)
            assertEquals(case["sum"], textOf(overQ), "over the second operand")

            if (case["q"] != IDENTITY) {
                val q = point(case["q"])
                val overAffine = scaled(point(case["p"]), 9)
                arithmetic.addAffine(overAffine, overAffine, q.x, q.y)
                assertEquals(case["sum"], textOf(overAffine), "with an affine point")
            }
            if (case["p"] == case["q"]) {
                val double = scaled(point(case["p"]), 10)
                arithmetic.double(double, double)
                assertEquals(case["sum"], textOf(double), "a double")
            }
        }
    }

    @Test
    fun multiplesOfAnyPointMatch() {
        pointMultiples.forEachCaseOfCurve { case ->
            val k = scalar(case.bytes("k"))

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 11))) {
                assertEquals(case["product"], textOf(curve.multiply(k, p)))
                assertEquals(case["p"], textOf(p), "the point")
            }
            assertEquals(case["k"], bytesToHex(k.toBytes()), "the scalar")
        }
    }

    @Test
    fun multiplesOfTheBasePointMatch() {
        val base = textOf(curve.newBasePoint())

        pointMultiples.forEachCaseOfCurve({ it["p"] == base }) { case ->
            val k = scalar(case.bytes("k"))

            assertEquals(case["product"], textOf(curve.multiplyBase(k)))
            assertEquals(case["k"], bytesToHex(k.toBytes()), "the scalar")
        }
    }

    @Test
    fun sumsOfTwoMultiplesMatch() {
        pointDoubleMultiples.forEachCaseOfCurve { case ->
            val a = scalar(case.bytes("a"))
            val b = scalar(case.bytes("b"))

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 12))) {
                assertEquals(case["sum"], textOf(curve.multiplyAndAddVariableTime(a, b, p)))
                assertEquals(case["p"], textOf(p), "the point")
            }
            assertEquals(case["a"], bytesToHex(a.toBytes()), "the scalar of the base point")
            assertEquals(case["b"], bytesToHex(b.toBytes()), "the scalar of the point")
        }
    }

    /** Checks x of k·G, computed in two ways, and returns the point. */
    protected fun assertBaseMultiple(expectedX: String, k: ByteArray): Point<E> {
        val fromTable = curve.multiplyBase(scalar(k))
        val withoutTable = curve.multiply(scalar(k), curve.newBasePoint())

        assertEquals(textOf(fromTable), textOf(withoutTable))
        assertEquals(1, fromTable.normalize())
        assertEquals(expectedX, bytesToHex(fromTable.x.toBytes()))
        return fromTable
    }

    protected companion object {
        const val IDENTITY = "identity"
    }
}
