package dev.eukleis.curves.curve25519

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.curves.modular.LIMB_MASK
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.Modulus
import dev.eukleis.curves.modular.TOP_BITS
import dev.eukleis.curves.modular.TOP_MASK
import dev.eukleis.curves.modular.columnsOfProduct
import dev.eukleis.curves.modular.columnsOfSquare

/** A number modulo p = 2^255 - 19: a coordinate of a point of Curve25519. */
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
     * bounds of [columnsOfProduct]. The result is below 2^256 + 2^53, and its limbs are at most 2^26.
     */
    @Suppress("NOTHING_TO_INLINE")
    private inline fun reduceColumns(
        result: IntArray,
        c0: Long, c1: Long, c2: Long, c3: Long, c4: Long, c5: Long, c6: Long, c7: Long, c8: Long, c9: Long,
        c10: Long, c11: Long, c12: Long, c13: Long, c14: Long, c15: Long, c16: Long, c17: Long, c18: Long,
    ) {
        val mask = LIMB_MASK.toLong()
        // The columns from 2^260 on, as h0 + h1·2^26 + ... + h9·2^234, each below 2^31. A whole
        // column times 608 would not fit in a Long.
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

        // 2^260 is 608 mod p. Each sum is below 2^57.
        val t0 = c0 + h0 * FOLD
        val t1 = c1 + h1 * FOLD + (t0 shr LIMB_BITS)
        val t2 = c2 + h2 * FOLD + (t1 shr LIMB_BITS)
        val t3 = c3 + h3 * FOLD + (t2 shr LIMB_BITS)
        val t4 = c4 + h4 * FOLD + (t3 shr LIMB_BITS)
        val t5 = c5 + h5 * FOLD + (t4 shr LIMB_BITS)
        val t6 = c6 + h6 * FOLD + (t5 shr LIMB_BITS)
        val t7 = c7 + h7 * FOLD + (t6 shr LIMB_BITS)
        val t8 = c8 + h8 * FOLD + (t7 shr LIMB_BITS)
        val t9 = c9 + h9 * FOLD + (t8 shr LIMB_BITS)

        // The bits from 256 on, below 2^35: 2^256 is 38 mod p.
        val u0 = (t0 and mask) + (t9 shr TOP_BITS) * 38
        val u1 = (t1 and mask) + (u0 shr LIMB_BITS)
        result[0] = u0.toInt() and LIMB_MASK
        result[1] = u1.toInt() and LIMB_MASK
        // u1 is below 2^26 + 2^15, so at most 1 goes to limb 2.
        result[2] = (t2.toInt() and LIMB_MASK) + (u1 shr LIMB_BITS).toInt()
        result[3] = t3.toInt() and LIMB_MASK
        result[4] = t4.toInt() and LIMB_MASK
        result[5] = t5.toInt() and LIMB_MASK
        result[6] = t6.toInt() and LIMB_MASK
        result[7] = t7.toInt() and LIMB_MASK
        result[8] = t8.toInt() and LIMB_MASK
        result[9] = t9.toInt() and TOP_MASK
    }

    /**
     * Sets this to a square root of [u]/[v], and returns 1. When u/v has no square root, it returns 0,
     * and this is no such root. v is not 0. None of the numbers is a secret, and this is another
     * object than both.
     */
    fun setToRootOfRatio(u: FieldElement, v: FieldElement): Int {
        // Section 5.1.3 of RFC 8032: this is (u/v)^((p + 3)/8) without a division,
        // u·v³·(u·v⁷)^((p - 5)/8).
        val cube = FieldElement()
        cube.setToSquare(v)
        cube.setToProduct(cube, v)
        setToSquare(cube)
        setToProduct(this, v)
        setToProduct(this, u)
        setToPower(this, ROOT_EXPONENT)
        setToProduct(this, cube)
        setToProduct(this, u)
        if (isRootOfRatio(u, v)) return 1
        // The square can also be -u/v. The product with a root of -1 is the root then.
        setToProduct(this, ROOT_OF_MINUS_ONE)
        return if (isRootOfRatio(u, v)) 1 else 0
    }

    private fun isRootOfRatio(u: FieldElement, v: FieldElement): Boolean {
        val product = FieldElement()
        product.setToSquare(this)
        product.setToProduct(product, v)
        return product.isEqualTo(u) == 1
    }

    companion object {
        private val P = Modulus("7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffed", shift = 0)

        /** 2^260 mod p */
        private const val FOLD = 32L * 19

        /**
         * (p - 5)/8 + p - 1. setToPower wants an exponent whose first four bits are not all 0, and the
         * power with the exponent p - 1 is 1, or 0 for the base 0.
         */
        private val ROOT_EXPONENT = hexToBytes("8fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffe9")

        /** 2^((p - 1)/4) */
        private val ROOT_OF_MINUS_ONE =
            checkNotNull(fromBytes(hexToBytes("2b8324804fc1df0b2b4d00993dfbd7a72f431806ad2fe478c4ee1b274a0ea0b0")))

        /**
         * The element that the 32 bytes from [offset] hold, with the highest first, or null when
         * their number is p or more.
         */
        fun fromBytes(bytes: ByteArray, offset: Int = 0): FieldElement? {
            val element = FieldElement()
            return if (element.setToBytes(bytes, offset) == 1) element else null
        }

        /** The number that 32 bytes hold, with the highest first, mod p. */
        fun fromBytesReduced(bytes: ByteArray): FieldElement {
            val element = FieldElement()
            element.setToBytes(bytes, 0)
            return element
        }
    }
}
