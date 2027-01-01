package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.ODD_MULTIPLES
import dev.eukleis.curves.modular.nonAdjacentFormVariableTime

/**
 * Returns [baseScalar]·B + [scalar]·[point], for scalars below n, as the verification of a signature
 * needs it.
 *
 * The time that it takes and the memory addresses that it reads depend on [scalar]. So no
 * argument can be a secret, and no function that takes a secret key can call it.
 */
internal fun <E : ModularInteger<E>> EdwardsCurve<E>.multiplyAndAddVariableTime(
    baseScalar: ByteArray,
    scalar: ByteArray,
    point: Point<E>,
): Point<E> {
    val arithmetic = PointArithmetic(this)

    // point, 3·point, 5·point, ..., 15·point
    val double = newPoint()
    arithmetic.double(double, point)
    val oddMultiples = List(ODD_MULTIPLES) { newPoint() }
    oddMultiples[0].setTo(point)
    for (index in 1..oddMultiples.lastIndex) arithmetic.add(oddMultiples[index], oddMultiples[index - 1], double)

    val result = newPoint()
    val negative = newPoint()
    val digits = nonAdjacentFormVariableTime(scalar)
    for (position in digits.indexOfLast { it != 0 } downTo 0) {
        arithmetic.double(result, result)
        val digit = digits[position]
        if (digit > 0) {
            arithmetic.add(result, result, oddMultiples[digit / 2])
        } else if (digit < 0) {
            negative.setToNegation(oddMultiples[-digit / 2])
            arithmetic.add(result, result, negative)
        }
    }

    // With the table of B, the first product takes no doublings, so the two need no common loop.
    arithmetic.add(result, result, multiplyBase(baseScalar))
    return result
}
