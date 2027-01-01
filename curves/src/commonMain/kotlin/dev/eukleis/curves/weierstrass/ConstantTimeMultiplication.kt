package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.DIGIT_BITS
import dev.eukleis.curves.modular.LARGEST_DIGIT
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.absolute
import dev.eukleis.curves.modular.areSameDigits
import dev.eukleis.curves.modular.signedDigits

// The multiplications for secret scalars. The same instructions run and the same memory addresses
// are read for every scalar: a digit never decides a branch or an index, only a mask from maskOf.
//
// Both write the scalar with the digits from -7 to 8 of signedDigits. So only the multiples from 0
// to 8 have to be at hand.
//
// z of a result depends on the scalar and can tell something about it. So a caller normalizes the
// point before it uses x or y, and clears the point when they are secret.

/** Returns [scalar]·G. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.multiplyBase(scalar: S): Point<E> {
    val table = baseTable
    val arithmetic = newArithmetic()
    val result = newPoint()
    val sum = newPoint()
    val x = newFieldElement()
    val y = newFieldElement()
    val negative = newFieldElement()
    val digits = signedDigits(scalar)

    for ((position, digit) in digits.withIndex()) {
        val isNegative = digit ushr 31
        table.select(position, absolute(digit), x, y)
        negative.setToNegation(y)
        y.setToIf(isNegative, negative)
        // For the digit 0, x and y are no point, and the sum is not used.
        arithmetic.addAffine(sum, result, x, y)
        result.setToIf(1 - areSameDigits(digit, 0), sum)
    }

    digits.fill(0)
    arithmetic.clear()
    sum.clear()
    for (number in listOf(x, y, negative)) number.clear()
    return result
}

/** Returns [scalar]·[point]. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.multiply(scalar: S, point: Point<E>): Point<E> {
    val arithmetic = newArithmetic()
    val result = newPoint()
    val selected = newPoint()
    val negative = newFieldElement()
    val digits = signedDigits(scalar)

    // multiples[i] is i·point.
    val multiples = List(LARGEST_DIGIT + 1) { newPoint() }
    for (index in 1..LARGEST_DIGIT) arithmetic.add(multiples[index], multiples[index - 1], point)

    for (position in digits.indices.reversed()) {
        if (position != digits.lastIndex) repeat(DIGIT_BITS) { arithmetic.double(result, result) }
        val digit = digits[position]
        val size = absolute(digit)
        for ((index, multiple) in multiples.withIndex()) {
            selected.setToIf(areSameDigits(index, size), multiple)
        }
        negative.setToNegation(selected.y)
        selected.y.setToIf(digit ushr 31, negative)
        arithmetic.add(result, result, selected)
    }

    digits.fill(0)
    arithmetic.clear()
    selected.clear()
    negative.clear()
    return result
}
