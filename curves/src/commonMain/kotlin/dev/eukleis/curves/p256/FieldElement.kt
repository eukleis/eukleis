package dev.eukleis.curves.p256

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.modular.LIMB_MASK
import dev.eukleis.curves.modular.MONTGOMERY_SHIFT
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.Modulus
import dev.eukleis.curves.modular.montgomeryProduct

/** A number modulo p = 2^256 - 2^224 + 2^192 + 2^96 - 1: a coordinate of a point of P-256. */
internal class FieldElement : ModularInteger<FieldElement>(P) {
    override fun multiply(a: IntArray, b: IntArray, result: IntArray) {
        // p = 2^22·2^234 - 2^16·2^208 + 2^10·2^182 + 2^18·2^78 - 1
        montgomeryProduct(
            a, b, result,
            // -1/p mod 2^26 is 1, because p mod 2^26 is -1.
            quotient = { it and LIMB_MASK },
            m0 = { -it },
            m1 = { 0 },
            m2 = { 0 },
            m3 = { it shl 18 },
            m4 = { 0 },
            m5 = { 0 },
            m6 = { 0 },
            m7 = { it shl 10 },
            m8 = { -(it shl 16) },
            m9 = { it shl 22 },
        )
    }

    /**
     * Sets this to the square root of a that is a square itself, and returns 1. When a has no
     * square root, it returns 0, and this is not a root of a.
     */
    fun setToSquareRoot(a: FieldElement): Int = setToSquareRoot(a, ROOT_EXPONENT)

    companion object {
        private val P = Modulus("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", MONTGOMERY_SHIFT)

        /** (p + 1)/4 */
        private val ROOT_EXPONENT = hexToBytes("3fffffffc0000000400000000000000000000000400000000000000000000000")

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
