package dev.eukleis.curves.edwards

import dev.eukleis.core.bytesToHex
import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.curve25519.Edwards25519
import dev.eukleis.curves.curve25519.FieldElement
import dev.eukleis.curves.edwardsDoubleMultiples
import dev.eukleis.curves.edwardsEncodings
import dev.eukleis.curves.edwardsMultiples
import dev.eukleis.curves.edwardsSums
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The tests of what every [EdwardsCurve] does, on the one that Eukleis has. The expected values come
 * from Python: `src/commonTest/vectors/edwards.py` writes them.
 */
class EdwardsCurveTest {
    private val curve = Edwards25519
    private val arithmetic = PointArithmetic(curve)

    private fun fieldElement(bytes: ByteArray) = checkNotNull(FieldElement.fromBytes(bytes))

    /** The point that a vector file holds as x and y after each other. */
    private fun point(text: String): Point<FieldElement> {
        val bytes = hexToBytes(text)
        return curve.newPoint().also {
            it.setToAffine(fieldElement(bytes.copyOfRange(0, 32)), fieldElement(bytes.copyOfRange(32, 64)))
        }
    }

    /** The point in the form of the vector files. It leaves [point] as it is. */
    private fun textOf(point: Point<FieldElement>): String {
        // A wrong t gives a wrong sum only later, when the point is an operand.
        val product = FieldElement().also { it.setToProduct(point.x, point.y) }
        val other = FieldElement().also { it.setToProduct(point.t, point.z) }
        assertEquals(1, product.isEqualTo(other), "t·z = x·y")

        val copy = curve.newPoint()
        copy.setTo(point)
        copy.normalize()
        return bytesToHex(copy.x.toBytes() + copy.y.toBytes())
    }

    /**
     * The same point with other x, y, z and t, as a sum has them.
     *
     * @param seed a number that decides which ones
     */
    private fun scaled(point: Point<FieldElement>, seed: Byte): Point<FieldElement> {
        val factor = fieldElement(ByteArray(32) { ((seed + 7 * it) and 0x7f).toByte() })
        val result = curve.newPoint()
        result.x.setToProduct(point.x, factor)
        result.y.setToProduct(point.y, factor)
        result.z.setToProduct(point.z, factor)
        result.t.setToProduct(point.t, factor)
        return result
    }

    private fun prepared(point: Point<FieldElement>): PreparedPoint<FieldElement> {
        val affine = curve.newPoint().also { it.setTo(point) }
        affine.normalize()
        return curve.newPreparedPoint().also { curve.prepare(it, affine) }
    }

    @Test
    fun aNewPointIsTheIdentity() {
        assertEquals(1, curve.newPoint().isIdentity())
        assertEquals(IDENTITY, textOf(curve.newPoint()))
    }

    @Test
    fun pointsKeepTheirCoordinates() {
        edwardsSums.forEachCase { case ->
            val p = point(case["p"])

            assertEquals(case["p"], textOf(p))
            assertEquals(case["p"], textOf(scaled(p, 1)), "with another z")
            assertEquals(if (case["p"] == IDENTITY) 1 else 0, scaled(p, 1).isIdentity(), "is the identity")
        }
    }

    @Test
    fun sumsMatch() {
        edwardsSums.forEachCase { case ->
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
    fun sumsWithPreparedPointsMatch() {
        edwardsSums.forEachCase { case ->
            val q = prepared(point(case["q"]))
            val result = curve.newPoint()

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 5))) {
                arithmetic.add(result, p, q)
                assertEquals(case["sum"], textOf(result))
                assertEquals(case["p"], textOf(p), "the first operand")
            }
        }
    }

    @Test
    fun doublesMatch() {
        edwardsSums.forEachCase({ it["p"] == it["q"] }) { case ->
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
        edwardsSums.forEachCase { case ->
            val overP = scaled(point(case["p"]), 7)
            arithmetic.add(overP, overP, point(case["q"]))
            assertEquals(case["sum"], textOf(overP), "over the first operand")

            val overQ = scaled(point(case["q"]), 8)
            arithmetic.add(overQ, point(case["p"]), overQ)
            assertEquals(case["sum"], textOf(overQ), "over the second operand")

            val withPrepared = scaled(point(case["p"]), 9)
            arithmetic.add(withPrepared, withPrepared, prepared(point(case["q"])))
            assertEquals(case["sum"], textOf(withPrepared), "with a prepared point")

            if (case["p"] == case["q"]) {
                val double = scaled(point(case["p"]), 10)
                arithmetic.double(double, double)
                assertEquals(case["sum"], textOf(double), "a double")
            }
        }
    }

    @Test
    fun negativesMatch() {
        edwardsSums.forEachCase({ it["sum"] == IDENTITY }) { case ->
            val negative = curve.newPoint()
            negative.setToNegation(scaled(point(case["p"]), 11))
            assertEquals(case["q"], textOf(negative))
        }
    }

    @Test
    fun multiplesOfTheBasePointMatch() {
        edwardsMultiples.forEachCase { case ->
            val k = case.bytes("k")

            assertEquals(case["product"], textOf(curve.multiplyBase(k)))
            assertEquals(case["k"], bytesToHex(k), "the scalar")
        }
    }

    @Test
    fun sumsOfTwoMultiplesMatch() {
        edwardsDoubleMultiples.forEachCase { case ->
            val a = case.bytes("a")
            val b = case.bytes("b")

            for (p in listOf(point(case["p"]), scaled(point(case["p"]), 12))) {
                assertEquals(case["sum"], textOf(curve.multiplyAndAddVariableTime(a, b, p)))
                assertEquals(case["p"], textOf(p), "the point")
            }
            assertEquals(case["a"], bytesToHex(a), "the scalar of the base point")
            assertEquals(case["b"], bytesToHex(b), "the scalar of the point")
        }
    }

    @Test
    fun encodingsOfPointsMatch() {
        edwardsEncodings.forEachCase { case ->
            val bytes = case.bytes("bytes")
            val decoded = curve.decodePoint(bytes)

            assertEquals(case["point"], decoded?.let { textOf(it.point) } ?: "none")
            assertEquals(case["canonical"] == "yes", decoded?.isCanonical ?: false, "whether the encoding is canonical")
            assertEquals(case["bytes"], bytesToHex(bytes), "the bytes")
        }
    }

    @Test
    fun pointsGiveTheirCanonicalEncoding() {
        edwardsEncodings.forEachCase({ it["canonical"] == "yes" }) { case ->
            assertEquals(case["bytes"], bytesToHex(encodePoint(scaled(point(case["point"]), 13))))
        }
    }

    private companion object {
        /** x = 0 and y = 1 */
        val IDENTITY = "0".repeat(64) + "1".padStart(64, '0')
    }
}
