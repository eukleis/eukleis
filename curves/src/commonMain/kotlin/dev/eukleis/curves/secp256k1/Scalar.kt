package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.MONTGOMERY_SHIFT
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.modular.Modulus
import dev.eukleis.curves.modular.montgomeryProduct

/** A number modulo n, the order of secp256k1: a private key, a nonce or a part of a signature. */
internal class Scalar : ModularInteger<Scalar>(N) {
    override fun multiply(a: IntArray, b: IntArray, result: IntArray) {
        montgomeryProduct(a, b, result, N.limbs, N.negativeInverse)
    }

    companion object {
        private val N = Modulus("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141", MONTGOMERY_SHIFT)

        /**
         * The scalar that the 32 bytes from [offset] hold, with the highest first, or null when
         * their number is n or more.
         */
        fun fromBytes(bytes: ByteArray, offset: Int = 0): Scalar? {
            val scalar = Scalar()
            return if (scalar.setToBytes(bytes, offset) == 1) scalar else null
        }

        /** The number that 32 bytes hold, with the highest first, mod n. */
        fun fromBytesReduced(bytes: ByteArray): Scalar {
            val scalar = Scalar()
            scalar.setToBytes(bytes, 0)
            return scalar
        }
    }
}
