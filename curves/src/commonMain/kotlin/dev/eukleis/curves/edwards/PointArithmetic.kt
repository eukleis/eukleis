package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger

/**
 * The addition of points of [curve], with the formulas of RFC 8032, section 5.1.4, and its names A
 * to H for the numbers between. They are from Hisil, Wong, Carter and Dawson, "Twisted Edwards curves
 * revisited", <https://eprint.iacr.org/2008/522>.
 *
 * The formulas are complete, because -1 is a square mod p and d is not: the same instructions add any
 * two points, also two equal points, a point and its negative, and the identity.
 *
 * An object holds the numbers between the steps, so that a multiplication creates them once.
 * Two threads must not use one object at the same time.
 */
internal class PointArithmetic<E : ModularInteger<E>>(private val curve: EdwardsCurve<E>) {
    private val a = curve.newFieldElement()
    private val b = curve.newFieldElement()
    private val c = curve.newFieldElement()
    private val d = curve.newFieldElement()
    private val e = curve.newFieldElement()
    private val f = curve.newFieldElement()
    private val g = curve.newFieldElement()
    private val h = curve.newFieldElement()
    private val temporary = curve.newFieldElement()

    /** Sets [result] to p + q. It can be the same object as [p] or [q]. */
    fun add(result: Point<E>, p: Point<E>, q: Point<E>) {
        a.setToDifference(p.y, p.x)
        temporary.setToDifference(q.y, q.x)
        a.setToProduct(a, temporary)
        b.setToSum(p.y, p.x)
        temporary.setToSum(q.y, q.x)
        b.setToProduct(b, temporary)
        c.setToProduct(p.t, curve.twiceD)
        c.setToProduct(c, q.t)
        d.setToProduct(p.z, q.z)
        d.setToMultiple(d, 2)
        setToSum(result)
    }

    /** Sets [result] to p + q. It can be the same object as [p]. */
    fun add(result: Point<E>, p: Point<E>, q: PreparedPoint<E>) {
        a.setToDifference(p.y, p.x)
        a.setToProduct(a, q.difference)
        b.setToSum(p.y, p.x)
        b.setToProduct(b, q.sum)
        c.setToProduct(p.t, q.product)
        d.setToMultiple(p.z, 2)
        setToSum(result)
    }

    private fun setToSum(result: Point<E>) {
        e.setToDifference(b, a)
        f.setToDifference(d, c)
        g.setToSum(d, c)
        h.setToSum(b, a)
        setToProducts(result)
    }

    /** Sets [result] to 2p. It can be the same object as [p]. */
    fun double(result: Point<E>, p: Point<E>) {
        a.setToSquare(p.x)
        b.setToSquare(p.y)
        c.setToSquare(p.z)
        c.setToMultiple(c, 2)
        h.setToSum(a, b)
        temporary.setToSum(p.x, p.y)
        temporary.setToSquare(temporary)
        e.setToDifference(h, temporary)
        g.setToDifference(a, b)
        f.setToSum(c, g)
        setToProducts(result)
    }

    private fun setToProducts(result: Point<E>) {
        result.x.setToProduct(e, f)
        result.y.setToProduct(g, h)
        result.t.setToProduct(e, h)
        result.z.setToProduct(f, g)
    }

    /** Overwrites the numbers between the steps, from which the operands can be computed. */
    fun clear() {
        for (number in listOf(a, b, c, d, e, f, g, h, temporary)) number.clear()
    }
}
