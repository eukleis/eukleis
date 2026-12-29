package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger

// The encoding of public keys of SEC 1. The compressed form is 02 for an even y or 03 for an odd
// one, and then x. The uncompressed form is 04, then x, then y.

private const val COMPRESSED_BYTES = 1 + BYTES

private const val UNCOMPRESSED_BYTES = 1 + 2 * BYTES

private const val EVEN_Y: Byte = 2

private const val ODD_Y: Byte = 3

private const val UNCOMPRESSED: Byte = 4

/**
 * The point of the public key that [bytes] hold in one of the two forms. Its z is 1.
 *
 * It throws an [IllegalArgumentException] when [bytes] hold no point, or the point at infinity.
 * A public key is no secret, so branches here depend on it.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.decodePoint(bytes: ByteArray): Point<E> {
    val isCompressed = bytes.size == COMPRESSED_BYTES
    require(isCompressed || bytes.size == UNCOMPRESSED_BYTES) {
        "a public key has $COMPRESSED_BYTES or $UNCOMPRESSED_BYTES bytes, not ${bytes.size}"
    }
    val first = bytes[0]
    require(if (isCompressed) first == EVEN_Y || first == ODD_Y else first == UNCOMPRESSED) {
        "a public key of ${bytes.size} bytes starts with ${if (isCompressed) "02 or 03" else "04"}, " +
            "not ${bytesToHex(byteArrayOf(first))}"
    }

    val x = requireNotNull(fieldElementFromBytes(bytes, 1)) { "x of the public key is p or more" }
    val point = if (isCompressed) {
        pointWithX(x, isOdd = first - EVEN_Y)
    } else {
        val y = requireNotNull(fieldElementFromBytes(bytes, 1 + BYTES)) { "y of the public key is p or more" }
        pointWith(x, y)
    }
    return requireNotNull(point) { "the public key is not a point of $name" }
}

/** The point with [x] and [y], or null when the curve has no such point. */
private fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.pointWith(x: E, y: E): Point<E>? {
    val squareOfY = newFieldElement()
    setToSquareOfY(squareOfY, x)
    val square = newFieldElement()
    square.setToSquare(y)
    return if (square.isEqualTo(squareOfY) == 1) newPoint().also { it.setToAffine(x, y) } else null
}

/**
 * The point with [x] whose y is odd when [isOdd] is 1 and even when it is 0, or null when the
 * curve has no point with [x]. The point is no secret.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.pointWithX(x: E, isOdd: Int): Point<E>? {
    val squareOfY = newFieldElement()
    setToSquareOfY(squareOfY, x)
    val y = newFieldElement()
    if (setToSquareRoot(y, squareOfY) == 0) return null
    if (y.isOdd() != isOdd) y.setToNegation(y)
    return newPoint().also { it.setToAffine(x, y) }
}

/** The uncompressed form of [point], whose z is 1. */
internal fun encodePoint(point: Point<*>): ByteArray =
    byteArrayOf(UNCOMPRESSED) + point.x.toBytes() + point.y.toBytes()

/** The 32 bytes of x of the point whose uncompressed form is [uncompressed]. */
internal fun xOf(uncompressed: ByteArray): ByteArray = uncompressed.copyOfRange(1, 1 + BYTES)

/** The compressed form of the point whose uncompressed form is [uncompressed]. */
internal fun compress(uncompressed: ByteArray): ByteArray {
    val compressed = uncompressed.copyOf(COMPRESSED_BYTES)
    compressed[0] = if (uncompressed.last().toInt() and 1 == 0) EVEN_Y else ODD_Y
    return compressed
}
