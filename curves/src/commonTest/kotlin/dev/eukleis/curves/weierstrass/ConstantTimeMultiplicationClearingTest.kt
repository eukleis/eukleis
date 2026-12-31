package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.secp256k1.Curve
import dev.eukleis.curves.secp256k1.FieldElement
import dev.eukleis.curves.secp256k1.Scalar
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

/** The caller clears the result of a multiplication, and the scalar. */
class ConstantTimeMultiplicationClearingTest {
    private val curve = RecordingCurve()

    @Test
    fun multiplyBaseLeavesOnlyItsResult() = leavesOnlyItsResult { curve.multiplyBase(it) }

    @Test
    fun multiplyLeavesOnlyItsResult() {
        val point = Curve.newBasePoint()
        leavesOnlyItsResult { curve.multiply(it, point) }
    }

    private fun leavesOnlyItsResult(multiply: (Scalar) -> Point<FieldElement>) {
        // Not a number of the curve under test, so that the scalar is not in its list.
        fun product(key: ByteArray) = multiply(checkNotNull(Scalar.fromBytes(key)))

        val result = product(hex(RecordingCurve.FIRST_KEY))
        val coordinates = listOf(result.x, result.y, result.z).map { bytesToHex(it.toBytes()) }

        assertEquals(coordinates.sorted(), curve.numbersThatDependOnTheKey { product(it) }.sorted())
    }
}
