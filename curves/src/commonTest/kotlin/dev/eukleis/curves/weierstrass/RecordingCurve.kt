package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.secp256k1.Curve
import dev.eukleis.curves.secp256k1.FieldElement
import dev.eukleis.curves.secp256k1.Scalar
import dev.eukleis.testkit.hex
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * secp256k1, with a list of the numbers that a function makes with it. A function clears the numbers
 * that tell something about a private key. They are local variables, and this list still has them
 * after the call.
 *
 * The list does not have the arrays of a function. The curve has a [PointArithmetic] of its own,
 * because it cannot see the numbers of the one of [Curve].
 */
internal class RecordingCurve : WeierstrassCurve<FieldElement, Scalar>(Curve.name, Curve.requiresLowS) {
    private val numbers = mutableListOf<ModularInteger<*>>()

    override val a = FieldElement()
    override val b = element("7")
    override val baseX = Curve.newBasePoint().x
    override val baseY = Curve.newBasePoint().y
    override val order get() = Curve.order

    override fun newFieldElement() = FieldElement().also { numbers += it }

    override fun fieldElementFromBytes(bytes: ByteArray, offset: Int) =
        Curve.fieldElementFromBytes(bytes, offset)?.also { numbers += it }

    override fun setToSquareRoot(result: FieldElement, number: FieldElement) = Curve.setToSquareRoot(result, number)

    override fun newScalar() = Scalar().also { numbers += it }

    override fun scalarFromBytes(bytes: ByteArray, offset: Int) =
        Curve.scalarFromBytes(bytes, offset)?.also { numbers += it }

    override fun scalarFromBytesReduced(bytes: ByteArray) = Curve.scalarFromBytesReduced(bytes).also { numbers += it }

    override fun newArithmetic(): PointArithmetic<FieldElement> = Arithmetic(::newFieldElement)

    /** a is 0, and 3b is 21. */
    private class Arithmetic(newFieldElement: () -> FieldElement) : PointArithmetic<FieldElement>(newFieldElement) {
        private val threeB = element("15")

        override fun setTerms() {
            u.setToProduct(threeB, zz)
            v.setToProduct(threeB, xz)
            w.setToMultiple(xx, 3)
        }
    }

    /**
     * Calls [function] with [FIRST_KEY] and then with [SECOND_KEY], and returns the numbers that
     * depend on the key, as the first call leaves them. These are the numbers that the second call
     * leaves with another value. Two numbers can have the same value: one of them can be a copy that
     * the function should have cleared.
     */
    fun numbersThatDependOnTheKey(function: (key: ByteArray) -> Unit): List<String> {
        // The first use makes the table, which does not depend on a key.
        baseTable
        val (first, second) = listOf(FIRST_KEY, SECOND_KEY).map { key ->
            numbers.clear()
            function(hex(key))
            numbers.map { bytesToHex(it.toBytes()) }
        }
        assertTrue(first.isNotEmpty(), "the function made no number with this curve")
        assertEquals(first.size, second.size, "the count of the numbers")
        return first.indices.filter { first[it] != second[it] }.map { first[it] }
    }

    companion object {
        // At its end, a multiplication holds numbers that depend only on the last digit it used.
        // That is the highest signed digit in one function and the lowest in the other. The highest
        // digits of these two keys are 0 and 1, and the lowest are -1 and 0.
        const val FIRST_KEY = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        const val SECOND_KEY = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"

        private fun element(hex: String): FieldElement = checkNotNull(FieldElement.fromBytes(hex(hex.padStart(64, '0'))))
    }
}
