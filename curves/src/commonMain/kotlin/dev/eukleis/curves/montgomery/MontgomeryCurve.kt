package dev.eukleis.curves.montgomery

import dev.eukleis.curves.modular.ModularInteger

/**
 * An elliptic curve v² = u³ + A·u² + u mod p, as the functions of RFC 7748 use it: a point is only
 * its u. Every number mod p is u of a point of this curve or of its twist, which is the curve with
 * the other values of v², and the functions work for both.
 *
 * @property name the name of the key exchange in texts for the caller
 * @property a24 (A - 2)/4
 * @property scalarBits how many bits a scalar has after [clamp]
 * @param E the class of the numbers mod p
 */
internal abstract class MontgomeryCurve<E : ModularInteger<E>>(
    val name: String,
    val a24: Int,
    val scalarBits: Int,
) {
    /**
     * u of the points whose order divides every scalar after [clamp], on the curve and on its twist.
     * Each such scalar sends them to the identity, and the functions of RFC 7748 then return 0.
     */
    abstract val lowOrderU: List<E>

    /** A new number, which is 0. */
    abstract fun newFieldElement(): E

    /** The number that [bytes] hold, with the lowest first, as the function decodeUCoordinate of RFC 7748 reads it. */
    abstract fun decodeU(bytes: ByteArray): E

    /** The bytes of [u], with the lowest first. */
    fun encodeU(u: E): ByteArray = u.toBytes().apply { reverse() }

    /** Sets the bits of [scalar] that RFC 7748 fixes. The highest bit is 1 after it, and the lowest is 0. */
    abstract fun clamp(scalar: ByteArray)

    /**
     * u of the point k·B, where B is the base point. [scalar] holds k after [clamp], but with the
     * highest byte first.
     *
     * The same instructions run and the same array indices are read for every scalar.
     */
    abstract fun multiplyBase(scalar: ByteArray): E
}
