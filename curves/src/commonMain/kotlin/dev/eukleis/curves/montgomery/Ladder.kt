package dev.eukleis.curves.montgomery

import dev.eukleis.curves.modular.ModularInteger

/**
 * u of the point k·P, in bytes with the lowest first. [scalar] holds k before
 * [MontgomeryCurve.clamp], and [u] is u of P.
 *
 * The same instructions run and the same array indices are read for every scalar.
 */
internal fun <E : ModularInteger<E>> MontgomeryCurve<E>.multiply(scalar: ByteArray, u: E): ByteArray {
    val k = scalar.copyOf()
    clamp(k)
    val ladder = Ladder(this, u)
    var isSwapped = 0
    for (index in scalarBits - 1 downTo 0) {
        val bit = (k[index / 8].toInt() ushr (index % 8)) and 1
        ladder.swapIf(isSwapped xor bit)
        ladder.step()
        isSwapped = bit
    }
    k.fill(0)
    // The points are in their own places here, because the lowest bit of a clamped scalar is 0.
    val product = ladder.finish()
    val bytes = encodeU(product)
    product.clear()
    return bytes
}

/**
 * The Montgomery ladder of RFC 7748, section 5, with the names of the RFC.
 *
 * It holds the points m·P as x2 : z2 and (m + 1)·P as x3 : z3, where u is x/z and m is the number
 * that the bits so far make. It starts with m = 0.
 *
 * @param x1 u of P
 */
private class Ladder<E : ModularInteger<E>>(private val curve: MontgomeryCurve<E>, private val x1: E) {
    private val x2 = curve.newFieldElement().also { it.setToOne() }
    private val z2 = curve.newFieldElement()
    private val x3 = curve.newFieldElement().also { it.setTo(x1) }
    private val z3 = curve.newFieldElement().also { it.setToOne() }

    private val a = curve.newFieldElement()
    private val b = curve.newFieldElement()
    private val c = curve.newFieldElement()
    private val d = curve.newFieldElement()
    private val e = curve.newFieldElement()

    /** Swaps the two points when [condition] is 1. */
    fun swapIf(condition: Int) {
        x2.swapIf(condition, x3)
        z2.swapIf(condition, z3)
    }

    /** Doubles the point x2 : z2, and sets x3 : z3 to the sum of the two points. */
    fun step() {
        a.setToSum(x2, z2)
        b.setToDifference(x2, z2)
        c.setToSum(x3, z3)
        d.setToDifference(x3, z3)
        // From here on, d is DA and c is CB.
        d.setToProduct(d, a)
        c.setToProduct(c, b)
        // From here on, a is AA and b is BB.
        a.setToSquare(a)
        b.setToSquare(b)
        e.setToDifference(a, b)

        x3.setToSum(d, c)
        x3.setToSquare(x3)
        z3.setToDifference(d, c)
        z3.setToSquare(z3)
        z3.setToProduct(x1, z3)
        x2.setToProduct(a, b)
        z2.setToLargeMultiple(e, curve.a24)
        z2.setToSum(a, z2)
        z2.setToProduct(e, z2)
    }

    /** u of the point x2 : z2, or 0 for the identity. It clears every other number. */
    fun finish(): E {
        z2.setToInverse(z2)
        x2.setToProduct(x2, z2)
        for (number in listOf(z2, x3, z3, a, b, c, d, e)) number.clear()
        return x2
    }
}
