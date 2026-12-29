package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger

/**
 * An elliptic curve y² = x³ + a·x + b mod p whose number of points is a prime n, with a base
 * point G.
 *
 * @param E the class of the numbers mod p
 * @param S the class of the numbers mod n
 */
internal abstract class WeierstrassCurve<E : ModularInteger<E>, S : ModularInteger<S>> {
    /** x of G */
    protected abstract val baseX: E

    /** y of G */
    protected abstract val baseY: E

    /**
     * The first use makes the table. That takes some milliseconds in a new JVM, and about 0.1 s
     * on JS. Threads that use it at the same time wait for one table.
     */
    val baseTable: BasePointTable<E> by lazy { BasePointTable(this) }

    /** A new number, which is 0. */
    abstract fun newFieldElement(): E

    abstract fun newArithmetic(): PointArithmetic<E>

    /** A new point, which is the identity. */
    fun newPoint(): Point<E> =
        Point(newFieldElement(), newFieldElement(), newFieldElement()).also { it.setToIdentity() }

    /** A new point, which is G. */
    fun newBasePoint(): Point<E> = newPoint().also { it.setToAffine(baseX, baseY) }
}
