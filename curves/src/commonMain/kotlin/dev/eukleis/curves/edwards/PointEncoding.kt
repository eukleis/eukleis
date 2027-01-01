package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger

// The encoding of points of RFC 8032, section 5.1.2: y in 255 bits with the lowest byte first, and
// then the lowest bit of x, which tells x from -x.

/**
 * A point that 32 bytes stand for. Its z is 1.
 *
 * @property isCanonical whether the bytes are the ones that [encodePoint] gives for the point. Some
 * points have a second encoding, with a y of p or more, or with a 1 for the lowest bit of x = 0. RFC
 * 8032 refuses these encodings, and ZIP 215 accepts them.
 */
internal class DecodedPoint<E : ModularInteger<E>>(val point: Point<E>, val isCanonical: Boolean)

/**
 * The point that the 32 bytes of [bytes] stand for, or null when the curve has no such point. The
 * point is no secret.
 */
internal fun <E : ModularInteger<E>> EdwardsCurve<E>.decodePoint(bytes: ByteArray): DecodedPoint<E>? {
    val number = bytes.reversedArray()
    val isOdd = (number[0].toInt() ushr 7) and 1
    number[0] = (number[0].toInt() and 0x7f).toByte()
    val y = fieldElementFromBytesReduced(number)

    // x² = (y² - 1)/(d·y² + 1)
    val one = newFieldElement().also { it.setToOne() }
    val numerator = newFieldElement()
    numerator.setToSquare(y)
    val denominator = newFieldElement()
    denominator.setToProduct(numerator, d)
    denominator.setToSum(denominator, one)
    numerator.setToDifference(numerator, one)
    val x = newFieldElement()
    if (setToRootOfRatio(x, numerator, denominator) == 0) return null

    val isCanonical = fieldElementFromBytes(number) != null && (isOdd == 0 || x.isZero() == 0)
    if (x.isOdd() != isOdd) x.setToNegation(x)
    return DecodedPoint(newPoint().also { it.setToAffine(x, y) }, isCanonical)
}

/** The 32 bytes of [point]. It normalizes the point. */
internal fun <E : ModularInteger<E>> encodePoint(point: Point<E>): ByteArray {
    point.normalize()
    val bytes = point.y.toBytes()
    bytes.reverse()
    bytes[bytes.lastIndex] = (bytes.last().toInt() or (point.x.isOdd() shl 7)).toByte()
    return bytes
}
