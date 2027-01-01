@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.modular

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf

// The digits of a scalar k, with which a multiplication adds few points for k·P. Digits with a sign
// need fewer multiples of P at hand, because the negative of a point costs almost nothing.

/** The number of bits that a digit of [signedDigits] stands for. */
internal const val DIGIT_BITS = 4

/** The largest digit of [signedDigits]. The smallest one is 1 - LARGEST_DIGIT. */
internal const val LARGEST_DIGIT = 1 shl (DIGIT_BITS - 1)

/** The number of digits of [signedDigits]: 64 for the 256 bits of a scalar, and one for the last carry. */
internal const val DIGITS = 256 / DIGIT_BITS + 1

/** The [signedDigits] of the bytes of [scalar]. The caller clears the array. */
internal fun signedDigits(scalar: ModularInteger<*>): IntArray {
    val bytes = scalar.toBytes()
    val digits = signedDigits(bytes)
    bytes.fill(0)
    return digits
}

/**
 * The digits of k in base 16, the lowest first: k = d0 + 16·d1 + 16²·d2 + ..., where each of the
 * [DIGITS] digits is from -7 to 8. [scalar] holds k in 32 bytes with the highest first.
 *
 * This is for secret scalars. The same instructions run and the same array indices are read for
 * every scalar. The caller clears the array.
 */
internal fun signedDigits(scalar: ByteArray): IntArray {
    val digits = IntArray(DIGITS)
    var carry = 0
    for (position in 0 until DIGITS - 1) {
        // From 0 to 255. On JS, ushr would make a number above 2^31 from a negative byte, and V8 does
        // not store such a number as an integer.
        val byte = scalar[scalar.lastIndex - position / 2].toInt() and 0xff
        val digit = ((byte ushr (position % 2 * DIGIT_BITS)) and 0xf) + carry
        // 1 for a digit above 8: 16 less here is 1 more in the next digit.
        carry = (LARGEST_DIGIT - digit) ushr 31
        digits[position] = digit - (carry shl DIGIT_BITS)
    }
    digits[DIGITS - 1] = carry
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
internal fun absolute(digit: Int): Int {
    val mask = maskOf(digit ushr 31)
    return (digit xor mask) - mask
}

/** The number of bits that a digit of [nonAdjacentFormVariableTime] other than 0 covers. */
private const val WINDOW_BITS = 5

/** The number of odd multiples of a point that [nonAdjacentFormVariableTime] needs: 1, 3, 5, ..., 15. */
internal const val ODD_MULTIPLES = 1 shl (WINDOW_BITS - 2)

/**
 * The digits of k in base 2, the lowest first. Each is 0 or an odd number from -15 to 15, and at
 * least four zeros follow a digit other than 0. So about every sixth digit is not 0. [scalar] holds
 * k in 32 bytes with the highest first.
 *
 * The time that it takes depends on the scalar, so the scalar must not be a secret. [signedDigits] is
 * for secrets.
 */
internal fun nonAdjacentFormVariableTime(scalar: ByteArray): IntArray {
    fun bit(position: Int): Int =
        if (position < 256) (scalar[scalar.lastIndex - position / 8].toInt() ushr (position % 8)) and 1 else 0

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
