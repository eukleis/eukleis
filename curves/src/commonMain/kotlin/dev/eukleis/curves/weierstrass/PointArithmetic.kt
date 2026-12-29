package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger

/**
 * The addition of points of a curve y² = x³ + a·x + b whose number of points is odd.
 *
 * The formulas are those of Renes, Costello and Batina, "Complete addition formulas for prime
 * order elliptic curves", <https://eprint.iacr.org/2015/1060>. They are complete: the same
 * instructions add any two points, also two equal points, a point and its negative, and the
 * identity.
 *
 * With the products xx = x1·x2, yy = y1·y2, zz = z1·z2, xy = x1·y2 + x2·y1, yz = y1·z2 + y2·z1
 * and xz = x1·z2 + x2·z1, and with the three terms
 *
 * - u = a·xz + 3b·zz
 * - v = a·xx + 3b·xz - a²·zz
 * - w = 3xx + a·zz
 *
 * the sum of two points is
 *
 * - x = xy·(yy - u) - yz·v
 * - y = w·v + (yy + u)·(yy - u)
 * - z = yz·(yy + u) + xy·w
 *
 * Only the three terms depend on the curve, and [setTerms] computes them.
 *
 * An object holds the numbers between the steps, so that a multiplication creates them once.
 * Two threads must not use one object at the same time.
 */
internal abstract class PointArithmetic<E : ModularInteger<E>>(newFieldElement: () -> E) {
    protected val xx = newFieldElement()
    protected val yy = newFieldElement()
    protected val zz = newFieldElement()
    protected val xy = newFieldElement()
    protected val yz = newFieldElement()
    protected val xz = newFieldElement()
    protected val u = newFieldElement()
    protected val v = newFieldElement()
    protected val w = newFieldElement()

    /** yy + u */
    protected val plus = newFieldElement()

    /** yy - u */
    protected val minus = newFieldElement()

    protected val temporary = newFieldElement()

    /** Computes [u], [v] and [w] from [xx], [zz] and [xz]. It can overwrite [temporary]. */
    protected abstract fun setTerms()

    /** Sets [result] to p + q. It can be the same object as [p] or [q]. */
    fun add(result: Point<E>, p: Point<E>, q: Point<E>) {
        xx.setToProduct(p.x, q.x)
        yy.setToProduct(p.y, q.y)
        zz.setToProduct(p.z, q.z)
        // (x1 + y1)·(x2 + y2) - xx - yy takes one product, and x1·y2 + x2·y1 takes two.
        setToMixedProduct(xy, p.x, p.y, q.x, q.y, xx, yy)
        setToMixedProduct(yz, p.y, p.z, q.y, q.z, yy, zz)
        setToMixedProduct(xz, p.x, p.z, q.x, q.z, xx, zz)
        setToSum(result)
    }

    /**
     * Sets [result] to p + (x, y), where (x, y) are the coordinates of a point. It can be the same
     * object as [p].
     */
    fun addAffine(result: Point<E>, p: Point<E>, x: E, y: E) {
        xx.setToProduct(p.x, x)
        yy.setToProduct(p.y, y)
        zz.setTo(p.z)
        setToMixedProduct(xy, p.x, p.y, x, y, xx, yy)
        yz.setToProduct(y, p.z)
        yz.setToSum(yz, p.y)
        xz.setToProduct(x, p.z)
        xz.setToSum(xz, p.x)
        setToSum(result)
    }

    /** Sets [result] to 2p. It can be the same object as [p]. */
    open fun double(result: Point<E>, p: Point<E>) {
        xx.setToSquare(p.x)
        yy.setToSquare(p.y)
        zz.setToSquare(p.z)
        xy.setToProduct(p.x, p.y)
        xy.setToMultiple(xy, 2)
        yz.setToProduct(p.y, p.z)
        yz.setToMultiple(yz, 2)
        xz.setToProduct(p.x, p.z)
        xz.setToMultiple(xz, 2)
        setXAndYOfSum(result)
        // p is on the curve, so z of the sum is 8·y³·z.
        result.z.setToProduct(yz, yy)
        result.z.setToMultiple(result.z, 4)
    }

    /** Overwrites the numbers between the steps, from which the operands can be computed. */
    fun clear() {
        for (number in listOf(xx, yy, zz, xy, yz, xz, u, v, w, plus, minus, temporary)) number.clear()
    }

    /** Sets [result] to a1·b2 + a2·b1, where [aa] is a1·a2 and [bb] is b1·b2. */
    private fun setToMixedProduct(result: E, a1: E, b1: E, a2: E, b2: E, aa: E, bb: E) {
        result.setToSum(a1, b1)
        temporary.setToSum(a2, b2)
        result.setToProduct(result, temporary)
        temporary.setToSum(aa, bb)
        result.setToDifference(result, temporary)
    }

    private fun setToSum(result: Point<E>) {
        setXAndYOfSum(result)
        result.z.setToProduct(yz, plus)
        temporary.setToProduct(xy, w)
        result.z.setToSum(result.z, temporary)
    }

    private fun setXAndYOfSum(result: Point<E>) {
        setTerms()
        plus.setToSum(yy, u)
        minus.setToDifference(yy, u)
        result.x.setToProduct(xy, minus)
        temporary.setToProduct(yz, v)
        result.x.setToDifference(result.x, temporary)
        result.y.setToProduct(w, v)
        temporary.setToProduct(plus, minus)
        result.y.setToSum(result.y, temporary)
    }
}
