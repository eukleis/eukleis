package dev.eukleis.curves.secp256k1

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.curves.modular.LIMB_MASK
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.Modulus
import dev.eukleis.curves.modular.TOP_BITS
import dev.eukleis.curves.modular.TOP_MASK
import dev.eukleis.curves.modular.columnsOfProduct
import dev.eukleis.curves.modular.columnsOfSquare

/** A number modulo p = 2^256 - 2^32 - 977: a coordinate of a point of secp256k1. */
internal class FieldElement : ModularInteger<FieldElement>(P) {
    override fun multiply(a: IntArray, b: IntArray, result: IntArray) {
        columnsOfProduct(a, b) { c0, c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, c12, c13, c14, c15, c16, c17, c18 ->
            reduceColumns(result, c0, c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, c12, c13, c14, c15, c16, c17, c18)
        }
    }

    override fun square(a: IntArray, result: IntArray) {
        columnsOfSquare(a) { c0, c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, c12, c13, c14, c15, c16, c17, c18 ->
            reduceColumns(result, c0, c1, c2, c3, c4, c5, c6, c7, c8, c9, c10, c11, c12, c13, c14, c15, c16, c17, c18)
        }
    }

    /**
     * Writes c0 + c1·2^26 + c2·2^52 + ... + c18·2^468 mod p to [result], for columns within the
     * bounds of [columnsOfProduct]. The result is below 2^256 + 2^79, and its limbs are at most 2^26.
     */
    @Suppress("NOTHING_TO_INLINE")
    private inline fun reduceColumns(
        result: IntArray,
        c0: Long, c1: Long, c2: Long, c3: Long, c4: Long, c5: Long, c6: Long, c7: Long, c8: Long, c9: Long,
        c10: Long, c11: Long, c12: Long, c13: Long, c14: Long, c15: Long, c16: Long, c17: Long, c18: Long,
    ) {
        val mask = LIMB_MASK.toLong()
        // The columns from 2^260 on, as h0 + h1·2^26 + ... + h9·2^234, each below 2^31. h9 is
        // below 2^19.
        val h0 = c10 and mask
        val h1 = (c11 and mask) + (c10 shr LIMB_BITS)
        val h2 = (c12 and mask) + (c11 shr LIMB_BITS)
        val h3 = (c13 and mask) + (c12 shr LIMB_BITS)
        val h4 = (c14 and mask) + (c13 shr LIMB_BITS)
        val h5 = (c15 and mask) + (c14 shr LIMB_BITS)
        val h6 = (c16 and mask) + (c15 shr LIMB_BITS)
        val h7 = (c17 and mask) + (c16 shr LIMB_BITS)
        val h8 = (c18 and mask) + (c17 shr LIMB_BITS)
        val h9 = c18 shr LIMB_BITS

        // 2^260 is 16·(2^32 + 977) = 2^10·2^26 + 15632 mod p. So h9 also gives h9·2^10·2^260, and
        // that comes back to the first two limbs in the same way. Each sum is below 2^57.
        val again = h9 shl 10
        val t0 = c0 + h0 * FOLD + again * FOLD
        val t1 = c1 + h1 * FOLD + (h0 shl 10) + (again shl 10) + (t0 shr LIMB_BITS)
        val t2 = c2 + h2 * FOLD + (h1 shl 10) + (t1 shr LIMB_BITS)
        val t3 = c3 + h3 * FOLD + (h2 shl 10) + (t2 shr LIMB_BITS)
        val t4 = c4 + h4 * FOLD + (h3 shl 10) + (t3 shr LIMB_BITS)
        val t5 = c5 + h5 * FOLD + (h4 shl 10) + (t4 shr LIMB_BITS)
        val t6 = c6 + h6 * FOLD + (h5 shl 10) + (t5 shr LIMB_BITS)
        val t7 = c7 + h7 * FOLD + (h6 shl 10) + (t6 shr LIMB_BITS)
        val t8 = c8 + h8 * FOLD + (h7 shl 10) + (t7 shr LIMB_BITS)
        val t9 = c9 + h9 * FOLD + (h8 shl 10) + (t8 shr LIMB_BITS)

        // The bits from 256 on, below 2^35: 2^256 is 2^6·2^26 + 977 mod p.
        val over = t9 shr TOP_BITS
        val u0 = (t0 and mask) + over * 977
        val u1 = (t1 and mask) + (over shl 6) + (u0 shr LIMB_BITS)
        val u2 = (t2 and mask) + (u1 shr LIMB_BITS)
        result[0] = u0.toInt() and LIMB_MASK
        result[1] = u1.toInt() and LIMB_MASK
        result[2] = u2.toInt() and LIMB_MASK
        // u2 is below 2^26 + 2^16, so at most 1 goes to limb 3.
        result[3] = (t3.toInt() and LIMB_MASK) + (u2 shr LIMB_BITS).toInt()
        result[4] = t4.toInt() and LIMB_MASK
        result[5] = t5.toInt() and LIMB_MASK
        result[6] = t6.toInt() and LIMB_MASK
        result[7] = t7.toInt() and LIMB_MASK
        result[8] = t8.toInt() and LIMB_MASK
        result[9] = t9.toInt() and TOP_MASK
    }

    /**
     * Sets this to the square root of a that is a square itself, and returns 1. When a has no
     * square root, it returns 0, and this is not a root of a.
     */
    fun setToSquareRoot(a: FieldElement): Int = setToSquareRoot(a, ROOT_EXPONENT)

    companion object {
        private val P = Modulus("fffffffffffffffffffffffffffffffffffffffffffffffffffffffefffffc2f", shift = 0)

        /** (p + 1)/4 */
        private val ROOT_EXPONENT = hexToBytes("3fffffffffffffffffffffffffffffffffffffffffffffffffffffffbfffff0c")

        /** The lowest limb of 2^260 mod p. */
        private const val FOLD = 16L * 977

        /**
         * The element that the 32 bytes from [offset] hold, with the highest first, or null when
         * their number is p or more.
         */
        fun fromBytes(bytes: ByteArray, offset: Int = 0): FieldElement? {
            val element = FieldElement()
            return if (element.setToBytes(bytes, offset) == 1) element else null
        }
    }
}
