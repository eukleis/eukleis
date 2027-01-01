package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.ModularInteger

/**
 * An elliptic curve -x² + y² = 1 + d·x²·y² mod p with a base point B of prime order n, as EdDSA of
 * RFC 8032 uses it. -1 is a square mod p and d is not, so that [PointArithmetic] can add any two
 * points.
 *
 * The curve has 8·n points. So some of them are no multiple of B: each point is the sum of a multiple
 * of B and of a point of small order, which 8 points have. 8 times a point of small order is the
 * identity.
 *
 * @property name the name of the signature scheme in texts for the caller
 * @property scalars the numbers mod n
 * @param E the class of the numbers mod p
 */
internal abstract class EdwardsCurve<E : ModularInteger<E>>(val name: String, val scalars: ScalarArithmetic) {
    abstract val d: E

    /** x of B */
    protected abstract val baseX: E

    /** y of B */
    protected abstract val baseY: E

    /** 2d */
    val twiceD: E by lazy { newFieldElement().also { it.setToMultiple(d, 2) } }

    /**
     * The first use makes the table. That takes some milliseconds in a new JVM. Threads that use it
     * at the same time wait for one table.
     */
    val baseTable: BasePointTable<E> by lazy { BasePointTable(this) }

    /** A new number, which is 0. */
    abstract fun newFieldElement(): E

    /** The element that 32 bytes hold, with the highest first, or null when their number is p or more. */
    abstract fun fieldElementFromBytes(bytes: ByteArray): E?

    /** The number that 32 bytes hold, with the highest first, mod p. */
    abstract fun fieldElementFromBytesReduced(bytes: ByteArray): E

    /**
     * Sets [result] to a square root of [numerator]/[denominator], and returns 1. When there is none,
     * it returns 0, and [result] is no such root. [denominator] is not 0, and [result] is neither of
     * the two objects. None of the numbers is a secret.
     */
    abstract fun setToRootOfRatio(result: E, numerator: E, denominator: E): Int

    /**
     * Sets the bits of a private scalar that RFC 8032 fixes. Its first 32 bytes are in [scalar], the
     * lowest first. They hold a number below 2^255 afterwards.
     */
    abstract fun clamp(scalar: ByteArray)

    /** A new point, which is the identity. */
    fun newPoint(): Point<E> =
        Point(newFieldElement(), newFieldElement(), newFieldElement(), newFieldElement()).also {
            it.y.setToOne()
            it.z.setToOne()
        }

    /** A new point, which is B. */
    fun newBasePoint(): Point<E> = newPoint().also { it.setToAffine(baseX, baseY) }

    /** A new object for [prepare]. It is no point yet. */
    fun newPreparedPoint(): PreparedPoint<E> = PreparedPoint(newFieldElement(), newFieldElement(), newFieldElement())

    /** Sets [result] to [point], whose z is 1. */
    fun prepare(result: PreparedPoint<E>, point: Point<E>) {
        result.sum.setToSum(point.y, point.x)
        result.difference.setToDifference(point.y, point.x)
        result.product.setToProduct(point.t, twiceD)
    }
}
