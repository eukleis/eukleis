package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger

/**
 * A point of a curve -x² + y² = 1 + d·x²·y². Every point has coordinates, also the identity, which is
 * the point with x = 0 and y = 1.
 *
 * The coordinates of the point are [x]/[z] and [y]/[z], and [t]/[z] is their product. So many
 * quadruples stand for one point. z is never 0.
 *
 * [EdwardsCurve.newPoint] makes one, and [PointArithmetic] adds points.
 */
internal class Point<E : ModularInteger<E>>(val x: E, val y: E, val z: E, val t: E) {
    fun setTo(other: Point<E>) {
        x.setTo(other.x)
        y.setTo(other.y)
        z.setTo(other.z)
        t.setTo(other.t)
    }

    /** Sets this to the point with the coordinates [x] and [y]. */
    fun setToAffine(x: E, y: E) {
        this.x.setTo(x)
        this.y.setTo(y)
        z.setToOne()
        t.setToProduct(x, y)
    }

    fun setToNegation(other: Point<E>) {
        x.setToNegation(other.x)
        y.setTo(other.y)
        z.setTo(other.z)
        t.setToNegation(other.t)
    }

    /** Whether this is the identity: 1 or 0. */
    fun isIdentity(): Int = x.isZero() and y.isEqualTo(z)

    /** Brings z to 1, so that x and y are the coordinates of the point. */
    fun normalize() {
        z.setToInverse(z)
        x.setToProduct(x, z)
        y.setToProduct(y, z)
        t.setToProduct(x, y)
        z.setToOne()
    }

    /** Overwrites the numbers with 0. This stands for no point then. */
    fun clear() {
        for (number in listOf(x, y, z, t)) number.clear()
    }
}

/**
 * A point with the coordinates x and y in the form that an addition works with, which saves
 * two of its products: [sum] is y + x, [difference] is y - x, and [product] is 2d·x·y.
 *
 * [EdwardsCurve.prepare] computes them.
 */
internal class PreparedPoint<E : ModularInteger<E>>(val sum: E, val difference: E, val product: E) {
    /** Overwrites the numbers with 0. This stands for no point then. */
    fun clear() {
        for (number in listOf(sum, difference, product)) number.clear()
    }
}
