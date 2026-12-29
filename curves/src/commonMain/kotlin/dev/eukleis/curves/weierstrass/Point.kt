package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger

/**
 * A point of a curve y² = x³ + a·x + b, or the identity, which is the point at infinity.
 *
 * The coordinates of the point are [x]/[z] and [y]/[z], so many triples stand for one point. The
 * identity has z = 0 and any y other than 0. No other point has z = 0.
 *
 * [WeierstrassCurve.newPoint] makes one, and [PointArithmetic] adds points.
 */
internal class Point<E : ModularInteger<E>>(val x: E, val y: E, val z: E) {
    fun setTo(other: Point<E>) {
        x.setTo(other.x)
        y.setTo(other.y)
        z.setTo(other.z)
    }

    /** Sets this to [other] when [condition] is 1, and leaves it as it is when [condition] is 0. */
    fun setToIf(condition: Int, other: Point<E>) {
        x.setToIf(condition, other.x)
        y.setToIf(condition, other.y)
        z.setToIf(condition, other.z)
    }

    fun setToIdentity() {
        x.clear()
        y.setToOne()
        z.clear()
    }

    /** Sets this to the point with the coordinates [x] and [y]. */
    fun setToAffine(x: E, y: E) {
        this.x.setTo(x)
        this.y.setTo(y)
        z.setToOne()
    }

    /** Whether this is the identity: 1 or 0. */
    fun isIdentity(): Int = z.isZero()

    /**
     * Brings z to 1, so that x and y are the coordinates of the point, and returns 1.
     *
     * The identity has no coordinates. For the identity, the function returns 0, and x and y
     * are 0 afterwards, which are the coordinates of no point.
     */
    fun normalize(): Int {
        val isPoint = 1 - isIdentity()
        z.setToInverse(z)
        x.setToProduct(x, z)
        y.setToProduct(y, z)
        z.setToOne()
        return isPoint
    }

    /** Overwrites the numbers with 0. This stands for no point then. */
    fun clear() {
        x.clear()
        y.clear()
        z.clear()
    }
}
