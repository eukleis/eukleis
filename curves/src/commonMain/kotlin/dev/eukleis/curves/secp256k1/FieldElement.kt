package dev.eukleis.curves.secp256k1

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.curves.modular.LIMB_MASK
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.Modulus
import dev.eukleis.curves.modular.TOP_BITS
import dev.eukleis.curves.modular.TOP_MASK

/** A number modulo p = 2^256 - 2^32 - 977: a coordinate of a point of secp256k1. */
internal class FieldElement : ModularInteger<FieldElement>(P) {
    override fun multiply(a: IntArray, b: IntArray, result: IntArray) {
        val a0 = a[0].toLong()
        val a1 = a[1].toLong()
        val a2 = a[2].toLong()
        val a3 = a[3].toLong()
        val a4 = a[4].toLong()
        val a5 = a[5].toLong()
        val a6 = a[6].toLong()
        val a7 = a[7].toLong()
        val a8 = a[8].toLong()
        val a9 = a[9].toLong()
        val b0 = b[0].toLong()
        val b1 = b[1].toLong()
        val b2 = b[2].toLong()
        val b3 = b[3].toLong()
        val b4 = b[4].toLong()
        val b5 = b[5].toLong()
        val b6 = b[6].toLong()
        val b7 = b[7].toLong()
        val b8 = b[8].toLong()
        val b9 = b[9].toLong()

        reduceColumns(
            result,
            a0 * b0,
            a0 * b1 + a1 * b0,
            a0 * b2 + a1 * b1 + a2 * b0,
            a0 * b3 + a1 * b2 + a2 * b1 + a3 * b0,
            a0 * b4 + a1 * b3 + a2 * b2 + a3 * b1 + a4 * b0,
            a0 * b5 + a1 * b4 + a2 * b3 + a3 * b2 + a4 * b1 + a5 * b0,
            a0 * b6 + a1 * b5 + a2 * b4 + a3 * b3 + a4 * b2 + a5 * b1 + a6 * b0,
            a0 * b7 + a1 * b6 + a2 * b5 + a3 * b4 + a4 * b3 + a5 * b2 + a6 * b1 + a7 * b0,
            a0 * b8 + a1 * b7 + a2 * b6 + a3 * b5 + a4 * b4 + a5 * b3 + a6 * b2 + a7 * b1 + a8 * b0,
            a0 * b9 + a1 * b8 + a2 * b7 + a3 * b6 + a4 * b5 + a5 * b4 + a6 * b3 + a7 * b2 + a8 * b1 + a9 * b0,
            a1 * b9 + a2 * b8 + a3 * b7 + a4 * b6 + a5 * b5 + a6 * b4 + a7 * b3 + a8 * b2 + a9 * b1,
            a2 * b9 + a3 * b8 + a4 * b7 + a5 * b6 + a6 * b5 + a7 * b4 + a8 * b3 + a9 * b2,
            a3 * b9 + a4 * b8 + a5 * b7 + a6 * b6 + a7 * b5 + a8 * b4 + a9 * b3,
            a4 * b9 + a5 * b8 + a6 * b7 + a7 * b6 + a8 * b5 + a9 * b4,
            a5 * b9 + a6 * b8 + a7 * b7 + a8 * b6 + a9 * b5,
            a6 * b9 + a7 * b8 + a8 * b7 + a9 * b6,
            a7 * b9 + a8 * b8 + a9 * b7,
            a8 * b9 + a9 * b8,
            a9 * b9,
        )
    }

    override fun square(a: IntArray, result: IntArray) {
        val a0 = a[0].toLong()
        val a1 = a[1].toLong()
        val a2 = a[2].toLong()
        val a3 = a[3].toLong()
        val a4 = a[4].toLong()
        val a5 = a[5].toLong()
        val a6 = a[6].toLong()
        val a7 = a[7].toLong()
        val a8 = a[8].toLong()
        val a9 = a[9].toLong()

        reduceColumns(
            result,
            a0 * a0,
            2 * (a0 * a1),
            2 * (a0 * a2) + a1 * a1,
            2 * (a0 * a3 + a1 * a2),
            2 * (a0 * a4 + a1 * a3) + a2 * a2,
            2 * (a0 * a5 + a1 * a4 + a2 * a3),
            2 * (a0 * a6 + a1 * a5 + a2 * a4) + a3 * a3,
            2 * (a0 * a7 + a1 * a6 + a2 * a5 + a3 * a4),
            2 * (a0 * a8 + a1 * a7 + a2 * a6 + a3 * a5) + a4 * a4,
            2 * (a0 * a9 + a1 * a8 + a2 * a7 + a3 * a6 + a4 * a5),
            2 * (a1 * a9 + a2 * a8 + a3 * a7 + a4 * a6) + a5 * a5,
            2 * (a2 * a9 + a3 * a8 + a4 * a7 + a5 * a6),
            2 * (a3 * a9 + a4 * a8 + a5 * a7) + a6 * a6,
            2 * (a4 * a9 + a5 * a8 + a6 * a7),
            2 * (a5 * a9 + a6 * a8) + a7 * a7,
            2 * (a6 * a9 + a7 * a8),
            2 * (a7 * a9) + a8 * a8,
            2 * (a8 * a9),
            a9 * a9,
        )
    }

    /**
     * Writes c0 + c1·2^26 + c2·2^52 + ... + c18·2^468 mod p to [result].
     *
     * Bounds: a column is below 2^56 and c18 is below 2^45, as they are for operands within the
     * bounds of [limbs]. The result is below 2^256 + 2^79, and its limbs are at most 2^26.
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
