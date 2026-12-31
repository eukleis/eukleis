@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.weierstrass

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf
import dev.eukleis.curves.modular.ModularInteger

// The multiplications for secret scalars. The same instructions run and the same memory addresses
// are read for every scalar: a digit never decides a branch or an index, only a mask from maskOf.
//
// Both write the scalar with signed digits: k = d0 + 16·d1 + 16²·d2 + ..., where each digit is
// from -7 to 8. Only the multiples from 0 to 8 have to be at hand then, because the negative of a
// point costs almost nothing.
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

/** The number of bits that a digit stands for. */
private const val DIGIT_BITS = 4

/** The largest digit. The smallest one is 1 - LARGEST_DIGIT. */
internal const val LARGEST_DIGIT = 1 shl (DIGIT_BITS - 1)

/** The number of digits of a scalar: 64 for its 256 bits, and one for the last carry. */
internal const val DIGITS = 256 / DIGIT_BITS + 1

/** The [DIGITS] digits of [scalar], the lowest first. The caller clears the array. */
private fun signedDigits(scalar: ModularInteger<*>): IntArray {
    val bytes = scalar.toBytes()
    val digits = IntArray(DIGITS)
    var carry = 0
    for (position in 0 until DIGITS - 1) {
        // From 0 to 255. On JS, ushr would make a number above 2^31 from a negative byte, and V8 does
        // not store such a number as an integer.
        val byte = bytes[bytes.lastIndex - position / 2].toInt() and 0xff
        val digit = ((byte ushr (position % 2 * DIGIT_BITS)) and 0xf) + carry
        // 1 for a digit above 8: 16 less here is 1 more in the next digit.
        carry = (LARGEST_DIGIT - digit) ushr 31
        digits[position] = digit - (carry shl DIGIT_BITS)
    }
    digits[DIGITS - 1] = carry
    bytes.fill(0)
    return digits
}

/** Whether two digits are the same: 1 or 0. */
internal fun areSameDigits(first: Int, second: Int): Int {
    val difference = first xor second
    // Either the difference or its negative has the highest bit, unless the difference is 0.
    // The KDoc of maskOf says why the negative is 0 - difference.
    return 1 - ((difference or (0 - difference)) ushr 31)
}

/** The digit without its sign. */
private fun absolute(digit: Int): Int {
    val mask = maskOf(digit ushr 31)
    return (digit xor mask) - mask
}
