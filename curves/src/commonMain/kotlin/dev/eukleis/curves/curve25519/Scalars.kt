package dev.eukleis.curves.curve25519

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.edwards.ScalarArithmetic
import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.curves.modular.LIMB_MASK
import dev.eukleis.curves.modular.complementOf
import dev.eukleis.curves.modular.montgomeryProduct
import dev.eukleis.curves.modular.negativeInverseOf
import dev.eukleis.curves.modular.readBytes
import dev.eukleis.curves.modular.subtractIfNotBelow
import dev.eukleis.curves.modular.writeBytes

/**
 * The scalars of Ed25519: numbers mod n = 2^252 + 27742317777372353535851937790883648493, the order
 * of the base point. RFC 8032 calls it L.
 *
 * They are no `ModularInteger`, whose primes are close to 2^255 or 2^256.
 */
internal object Scalars : ScalarArithmetic {
    /** n */
    private val order = IntArray(LIMBS).also {
        readBytes(hexToBytes("1000000000000000000000000000000014def9dea2f79cd65812631a5cf5d3ed"), 0, it)
    }

    /** 2^256 - n */
    private val complement = complementOf(order)

    private val negativeInverse = negativeInverseOf(order)

    // 2^260, 2^516 and 2^520 mod n: the factors for setToProduct, which divides each product by 2^260.
    private val power260 = powerOfTwo(260)
    private val power516 = powerOfTwo(516)
    private val power520 = powerOfTwo(520)

    override fun remainder(number: ByteArray): ByteArray {
        val high = IntArray(LIMBS)
        val low = IntArray(LIMBS)
        readBytes(number, 0, high)
        readBytes(number, BYTES, low)
        // high·2^256 + low
        setToProduct(high, high, power516)
        setToProduct(low, low, power260)
        setToSum(high, high, low)
        low.fill(0)
        return toBytesAndClear(high)
    }

    override fun multiplyAndAdd(a: ByteArray, b: ByteArray, c: ByteArray): ByteArray {
        val result = IntArray(LIMBS)
        val other = IntArray(LIMBS)
        readBytes(a, 0, result)
        readBytes(b, 0, other)
        setToProduct(result, result, other)
        setToProduct(result, result, power520)
        readBytes(c, 0, other)
        setToSum(result, result, other)
        other.fill(0)
        return toBytesAndClear(result)
    }

    override fun isBelowOrder(number: ByteArray): Boolean {
        val limbs = IntArray(LIMBS)
        readBytes(number, 0, limbs)
        return subtractIfNotBelow(limbs, complement) == 0
    }

    /**
     * Sets [result] to a·b/2^260 mod n, or to that plus n, for [a] and [b] below 2^256. When one of
     * them is below n, the result is below n + 2^249.
     */
    private fun setToProduct(result: IntArray, a: IntArray, b: IntArray) {
        montgomeryProduct(a, b, result, order, negativeInverse)
    }

    /** Sets [result] to a + b, for [a] and [b] below 2^255. */
    private fun setToSum(result: IntArray, a: IntArray, b: IntArray) {
        var carry = 0
        for (index in result.indices) {
            val limb = a[index] + b[index] + carry
            result[index] = limb and LIMB_MASK
            carry = limb ushr LIMB_BITS
        }
    }

    /** The bytes of the remainder of [number], which is below 3n. It overwrites the array with 0. */
    private fun toBytesAndClear(number: IntArray): ByteArray {
        repeat(2) { subtractIfNotBelow(number, complement) }
        val bytes = writeBytes(number)
        number.fill(0)
        return bytes
    }

    /** 2^[exponent] mod n */
    private fun powerOfTwo(exponent: Int): IntArray {
        val power = IntArray(LIMBS)
        power[0] = 1
        repeat(exponent) {
            setToSum(power, power, power)
            subtractIfNotBelow(power, complement)
        }
        return power
    }
}
