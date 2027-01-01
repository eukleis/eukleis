@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.edwards

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf
import dev.eukleis.curves.modular.DIGITS
import dev.eukleis.curves.modular.LARGEST_DIGIT
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.areSameDigits
import dev.eukleis.curves.modular.inversesOf

/**
 * The [PreparedPoint] d·16^i·B, for each position i of a digit in a scalar and each d from 1 to
 * [LARGEST_DIGIT]. With them, a multiple of B needs one addition for each digit and no doubling.
 *
 * It takes 61 KB. [EdwardsCurve.baseTable] makes it once for each curve.
 */
internal class BasePointTable<E : ModularInteger<E>>(curve: EdwardsCurve<E>) {
    /** One point after the other: first those for the lowest digit, from d = 1 on. */
    private val limbs = IntArray(POSITIONS * LARGEST_DIGIT * LIMBS_OF_POINT)

    private val one = curve.newFieldElement().also { it.setToOne() }

    init {
        val points = multiplesOfBasePoint(curve)
        val inverses = inversesOf(points.map { it.z }, curve::newFieldElement)
        val affine = curve.newPoint()
        val prepared = curve.newPreparedPoint()
        for ((index, point) in points.withIndex()) {
            point.x.setToProduct(point.x, inverses[index])
            point.y.setToProduct(point.y, inverses[index])
            affine.setToAffine(point.x, point.y)
            curve.prepare(prepared, affine)
            val start = index * LIMBS_OF_POINT
            prepared.sum.limbs.copyInto(limbs, start)
            prepared.difference.limbs.copyInto(limbs, start + LIMBS)
            prepared.product.limbs.copyInto(limbs, start + 2 * LIMBS)
        }
    }

    private fun multiplesOfBasePoint(curve: EdwardsCurve<E>): List<Point<E>> {
        val arithmetic = PointArithmetic(curve)
        val points = ArrayList<Point<E>>(POSITIONS * LARGEST_DIGIT)
        // 16^i·B
        val unit = curve.newBasePoint()
        repeat(POSITIONS) {
            // unit, 2·unit, ... and at the end 8·unit, whose double is the next unit.
            val multiple = curve.newPoint()
            repeat(LARGEST_DIGIT) {
                arithmetic.add(multiple, multiple, unit)
                points += curve.newPoint().also { point -> point.setTo(multiple) }
            }
            arithmetic.double(unit, multiple)
        }
        return points
    }

    /**
     * Sets [result] to [digit]·16^[position]·B, for a digit from 0 to [LARGEST_DIGIT]. 0 gives the
     * identity.
     *
     * It reads the entries of every digit, so that the memory addresses do not depend on [digit].
     */
    fun select(position: Int, digit: Int, result: PreparedPoint<E>) {
        result.clear()
        val sum = result.sum.limbs
        val difference = result.difference.limbs
        val product = result.product.limbs
        var start = position * LARGEST_DIGIT * LIMBS_OF_POINT
        for (candidate in 1..LARGEST_DIGIT) {
            val mask = maskOf(areSameDigits(candidate, digit))
            for (index in 0 until LIMBS) {
                sum[index] = sum[index] or (limbs[start + index] and mask)
                difference[index] = difference[index] or (limbs[start + LIMBS + index] and mask)
                product[index] = product[index] or (limbs[start + 2 * LIMBS + index] and mask)
            }
            start += LIMBS_OF_POINT
        }
        // The identity has x = 0 and y = 1.
        val isIdentity = areSameDigits(digit, 0)
        result.sum.setToIf(isIdentity, one)
        result.difference.setToIf(isIdentity, one)
    }

    companion object {
        /** A scalar below 2^255 never carries into the last digit. */
        const val POSITIONS = DIGITS - 1

        private const val LIMBS_OF_POINT = 3 * LIMBS
    }
}
