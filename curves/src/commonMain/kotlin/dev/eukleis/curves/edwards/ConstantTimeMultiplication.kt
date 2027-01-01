package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.absolute
import dev.eukleis.curves.modular.signedDigits

/**
 * Returns [scalar]·B, for a scalar below 2^255.
 *
 * This is for secret scalars. The same instructions run and the same memory addresses are read for
 * every scalar: a digit never decides a branch or an index, only a mask from maskOf.
 *
 * z of the result depends on the scalar and can tell something about it. So a caller normalizes the
 * point before it uses x or y.
 */
internal fun <E : ModularInteger<E>> EdwardsCurve<E>.multiplyBase(scalar: ByteArray): Point<E> {
    val table = baseTable
    val arithmetic = PointArithmetic(this)
    val result = newPoint()
    val multiple = newPreparedPoint()
    val negative = newFieldElement()
    val digits = signedDigits(scalar)

    for (position in 0 until BasePointTable.POSITIONS) {
        val digit = digits[position]
        table.select(position, absolute(digit), multiple)
        // -x in place of x
        val isNegative = digit ushr 31
        multiple.sum.swapIf(isNegative, multiple.difference)
        negative.setToNegation(multiple.product)
        multiple.product.setToIf(isNegative, negative)
        arithmetic.add(result, result, multiple)
    }

    digits.fill(0)
    arithmetic.clear()
    multiple.clear()
    negative.clear()
    return result
}
