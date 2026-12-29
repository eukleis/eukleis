package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger

/**
 * Returns [baseScalar]·G + [scalar]·[point], as the verification of a signature needs it.
 *
 * The time that it takes and the memory addresses that it reads depend on [scalar]. So no
 * argument can be a secret, and no function that takes a secret key can call it.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.multiplyAndAddVariableTime(
    baseScalar: S,
    scalar: S,
    point: Point<E>,
): Point<E> {
    val arithmetic = newArithmetic()

    // point, 3·point, 5·point, ..., 15·point
    val double = newPoint()
    arithmetic.double(double, point)
    val oddMultiples = List(1 shl (WINDOW_BITS - 2)) { newPoint() }
    oddMultiples[0].setTo(point)
    for (index in 1..oddMultiples.lastIndex) arithmetic.add(oddMultiples[index], oddMultiples[index - 1], double)

    val result = newPoint()
    val negative = newPoint()
    val digits = nonAdjacentForm(scalar)
    for (position in digits.indexOfLast { it != 0 } downTo 0) {
        arithmetic.double(result, result)
        val digit = digits[position]
        if (digit > 0) {
            arithmetic.add(result, result, oddMultiples[digit / 2])
        } else if (digit < 0) {
            negative.setTo(oddMultiples[-digit / 2])
            negative.y.setToNegation(negative.y)
            arithmetic.add(result, result, negative)
        }
    }

    // With the table of G, the first product takes no doublings, so the two need no common loop.
    arithmetic.add(result, result, multiplyBase(baseScalar))
    return result
}

/** The number of bits that a digit other than 0 covers. */
private const val WINDOW_BITS = 5

/**
 * The digits of [scalar] in base 2, the lowest first. Each is 0 or an odd number from -15 to 15,
 * and at least four zeros follow a digit other than 0. So about every sixth digit is not 0.
 */
private fun nonAdjacentForm(scalar: ModularInteger<*>): IntArray {
    val bytes = scalar.toBytes()

    fun bit(position: Int): Int =
        if (position < 256) (bytes[bytes.lastIndex - position / 8].toInt() ushr (position % 8)) and 1 else 0

    // One more than the 256 bits, for the last carry.
    val digits = IntArray(257)
    var carry = 0
    var position = 0
    while (position < digits.size) {
        // This bit and the carry add up to 0 or 2. Then the digit is 0, and the carry stays.
        if (bit(position) == carry) {
            position++
            continue
        }
        var digit = carry
        for (index in 0 until WINDOW_BITS) digit += bit(position + index) shl index
        carry = digit ushr (WINDOW_BITS - 1)
        digits[position] = digit - (carry shl WINDOW_BITS)
        position += WINDOW_BITS
    }
    return digits
}
