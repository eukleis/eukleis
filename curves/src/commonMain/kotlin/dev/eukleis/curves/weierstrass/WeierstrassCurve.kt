package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.ModularInteger

/**
 * An elliptic curve y² = x³ + a·x + b mod p whose number of points is a prime n, with a base
 * point G.
 *
 * @property name the name of the curve in texts for the caller
 * @property requiresLowS the rule of the curve about s of an ECDSA signature: whether signing makes
 * s at most half of n, and verifying refuses a larger s when the caller does not decide
 * @param E the class of the numbers mod p
 * @param S the class of the numbers mod n
 */
internal abstract class WeierstrassCurve<E : ModularInteger<E>, S : ModularInteger<S>>(
    val name: String,
    val requiresLowS: Boolean,
) {
    protected abstract val a: E

    protected abstract val b: E

    /** x of G */
    protected abstract val baseX: E

    /** y of G */
    protected abstract val baseY: E

    /** n, which is below p on both curves */
    abstract val order: E

    /**
     * The first use makes the table. That takes some milliseconds in a new JVM, and about 0.1 s
     * on JS. Threads that use it at the same time wait for one table.
     */
    val baseTable: BasePointTable<E> by lazy { BasePointTable(this) }

    /** A new number, which is 0. */
    abstract fun newFieldElement(): E

    /**
     * The element that the 32 bytes from [offset] hold, with the highest first, or null when
     * their number is p or more.
     */
    abstract fun fieldElementFromBytes(bytes: ByteArray, offset: Int): E?

    /**
     * Sets [result] to the square root of [number] that is a square itself, and returns 1. When
     * [number] has no square root, it returns 0, and [result] is not a root of it.
     */
    abstract fun setToSquareRoot(result: E, number: E): Int

    /** Sets [result] to y² of the points that have this [x]. It must be another object than [x]. */
    fun setToSquareOfY(result: E, x: E) {
        // x³ + a·x + b = (x² + a)·x + b
        result.setToSquare(x)
        result.setToSum(result, a)
        result.setToProduct(result, x)
        result.setToSum(result, b)
    }

    /** A new scalar, which is 0. */
    abstract fun newScalar(): S

    /**
     * The scalar that the 32 bytes from [offset] hold, with the highest first, or null when their
     * number is n or more.
     */
    abstract fun scalarFromBytes(bytes: ByteArray, offset: Int = 0): S?

    /** The number that 32 bytes hold, with the highest first, mod n. */
    abstract fun scalarFromBytesReduced(bytes: ByteArray): S

    abstract fun newArithmetic(): PointArithmetic<E>

    /** A new point, which is the identity. */
    fun newPoint(): Point<E> =
        Point(newFieldElement(), newFieldElement(), newFieldElement()).also { it.setToIdentity() }

    /** A new point, which is G. */
    fun newBasePoint(): Point<E> = newPoint().also { it.setToAffine(baseX, baseY) }
}
