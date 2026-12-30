@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.weierstrass

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.ModularInteger

/**
 * The coordinates of d·16^i·G, for each position i of a digit in a scalar and each d from 1 to
 * [LARGEST_DIGIT]. With them, a multiple of G needs one addition for each digit and no doubling.
 *
 * It takes 42 KB. [WeierstrassCurve.baseTable] makes it once for each curve.
 */
internal class BasePointTable<E : ModularInteger<E>>(curve: WeierstrassCurve<E, *>) {
    /** x and y of one point after the other: first those for the lowest digit, from d = 1 on. */
    private val limbs = IntArray(DIGITS * LARGEST_DIGIT * LIMBS_OF_POINT)

    init {
        val points = multiplesOfBasePoint(curve)
        val inverses = inversesOfZ(curve, points)
        for ((index, point) in points.withIndex()) {
            point.x.setToProduct(point.x, inverses[index])
            point.y.setToProduct(point.y, inverses[index])
            point.x.limbs.copyInto(limbs, index * LIMBS_OF_POINT)
            point.y.limbs.copyInto(limbs, index * LIMBS_OF_POINT + LIMBS)
        }
    }

    private fun multiplesOfBasePoint(curve: WeierstrassCurve<E, *>): List<Point<E>> {
        val arithmetic = curve.newArithmetic()
        val points = ArrayList<Point<E>>(DIGITS * LARGEST_DIGIT)
        // 16^i·G
        val unit = curve.newBasePoint()
        repeat(DIGITS) {
            // unit, 2·unit, ... and at the end 8·unit, whose double is the next unit.
            val multiple = curve.newPoint()
            repeat(LARGEST_DIGIT) {
                arithmetic.add(multiple, multiple, unit)
                points += curve.newPoint().also { it.setTo(multiple) }
            }
            arithmetic.double(unit, multiple)
        }
        return points
    }

    /** 1/z of each point. It takes one inversion and three products for each point. No z is 0. */
    private fun inversesOfZ(curve: WeierstrassCurve<E, *>, points: List<Point<E>>): List<E> {
        // First, each entry is the product of z of all points before it.
        val results = List(points.size) { curve.newFieldElement() }
        val product = curve.newFieldElement()
        product.setToOne()
        for ((index, point) in points.withIndex()) {
            results[index].setTo(product)
            product.setToProduct(product, point.z)
        }
        // From the end on, the inverse of the product up to a point gives the inverse for that point.
        product.setToInverse(product)
        for (index in points.indices.reversed()) {
            results[index].setToProduct(results[index], product)
            product.setToProduct(product, points[index].z)
        }
        return results
    }

    /**
     * Sets [x] and [y] to the coordinates of [digit]·16^[position]·G. For the digit 0, it sets
     * both to 0, which is no point.
     *
     * It reads the entries of every digit, so that the memory addresses do not depend on [digit].
     */
    fun select(position: Int, digit: Int, x: E, y: E) {
        x.clear()
        y.clear()
        var start = position * LARGEST_DIGIT * LIMBS_OF_POINT
        for (candidate in 1..LARGEST_DIGIT) {
            val mask = maskOf(areSameDigits(candidate, digit))
            for (index in 0 until LIMBS) {
                x.limbs[index] = x.limbs[index] or (limbs[start + index] and mask)
                y.limbs[index] = y.limbs[index] or (limbs[start + LIMBS + index] and mask)
            }
            start += LIMBS_OF_POINT
        }
    }
}

private const val LIMBS_OF_POINT = 2 * LIMBS
