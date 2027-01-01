@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.modular

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf

/**
 * A number modulo a prime m of 255 or 256 bits: what the coordinates (mod p) and the scalars
 * (mod n) of a curve share. It starts as 0. [Modulus] says which primes the operations support.
 *
 * Each operation writes its result to the object it is called on, so that a loop over many of
 * them creates no objects. The object can be one of the operands too.
 *
 * ```
 * val x = FieldElement()
 * x.setToSum(a, b)
 * x.setToProduct(x, x)
 * ```
 *
 * A caller can use any result as an operand of any operation. No sequence of operations makes a
 * number too large. The same instructions run and the same array indices are read for every value
 * of the operands. A function that answers a question returns 1 for yes and 0 for no in place of
 * a `Boolean`, so that the caller can go on without a branch.
 *
 * @param E the class that extends this one
 */
internal abstract class ModularInteger<E : ModularInteger<E>>(private val modulus: Modulus) {
    /**
     * This number times 2^s mod m, or that plus a multiple of m. s is the shift of the [Modulus].
     * With a shift above 0, this is the Montgomery form of the number.
     *
     * Bounds, before and after each operation: limbs 0 to 8 are from 0 to 2^26 + 15, and limb 9 is
     * from 0 to 5·2^20 - 1. So the array holds a number below 2^256 + 2^254 + 2^213.
     */
    val limbs = IntArray(LIMBS)

    /**
     * Writes a·b/2^s mod m to [result], which can be the same array as [a] or [b]. The three arrays
     * keep to the bounds of [limbs].
     */
    protected abstract fun multiply(a: IntArray, b: IntArray, result: IntArray)

    /** Does the same as [multiply] with [a] twice. A class can override it with a faster way. */
    protected open fun square(a: IntArray, result: IntArray) {
        multiply(a, a, result)
    }

    fun setTo(other: E) {
        other.limbs.copyInto(limbs)
    }

    /** Sets this to [other] when [condition] is 1, and leaves it as it is when [condition] is 0. */
    fun setToIf(condition: Int, other: E) {
        val from = other.limbs
        val mask = maskOf(condition)
        for (index in limbs.indices) limbs[index] = limbs[index] xor (mask and (limbs[index] xor from[index]))
    }

    /** Swaps this and [other] when [condition] is 1, and leaves both as they are when it is 0. */
    fun swapIf(condition: Int, other: E) {
        val others = other.limbs
        val mask = maskOf(condition)
        for (index in limbs.indices) {
            val change = mask and (limbs[index] xor others[index])
            limbs[index] = limbs[index] xor change
            others[index] = others[index] xor change
        }
    }

    fun setToOne() {
        limbs.fill(0)
        limbs[0] = 1
        multiply(limbs, modulus.squareOfScale, limbs)
    }

    /** Sets this to a times [factor], a number from 0 to 4 that is not a secret. */
    fun setToMultiple(a: E, factor: Int) {
        val x = a.limbs
        setToLimbs { factor * x[it] }
    }

    /**
     * Sets this to a times [factor], a number from 0 to 2^17 that is not a secret. On Curve25519, it
     * takes about a sixth of the multiplications of [setToProduct]. [setToMultiple] is faster for a
     * factor up to 4.
     */
    fun setToLargeMultiple(a: E, factor: Int) {
        val x = a.limbs
        val limbs = limbs
        val complement = modulus.complement
        // Below 2^40. So the bits from 256 on are below 2^18, and a column is below 2^45.
        val last = x[LIMBS - 1].toLong() * factor
        val over = last shr TOP_BITS
        var carry = 0L
        for (index in 0 until LIMBS - 1) {
            val column = x[index].toLong() * factor + over * complement[index] + carry
            limbs[index] = column.toInt() and LIMB_MASK
            carry = column shr LIMB_BITS
        }
        // The complement has less than 2^17 in limb 8, so at most 2^17 + 2^10 comes from there.
        limbs[LIMBS - 1] = (last.toInt() and TOP_MASK) + carry.toInt()
    }

    /** Sets this to a + b. */
    fun setToSum(a: E, b: E) {
        val x = a.limbs
        val y = b.limbs
        setToLimbs { x[it] + y[it] }
    }

    /** Sets this to a - b. */
    fun setToDifference(a: E, b: E) {
        val x = a.limbs
        val y = b.limbs
        val fourTimes = modulus.fourTimes
        setToLimbs { x[it] + fourTimes[it] - y[it] }
    }

    /** Sets this to -a. */
    fun setToNegation(a: E) {
        val x = a.limbs
        val fourTimes = modulus.fourTimes
        setToLimbs { fourTimes[it] - x[it] }
    }

    /**
     * Sets this to the number with the limbs that [limb] returns for the indices 0 to 9, and
     * brings the limbs within the bounds of [limbs].
     *
     * Each limb has to be from 0 to 2^28 + 2^27, and the last one below 6·2^22. Then `over` is at
     * most 5, a column is below 2^30, and at most 15 goes from one limb to the next.
     */
    private inline fun setToLimbs(limb: (Int) -> Int) {
        val limbs = limbs
        val complement = modulus.complement
        val last = limb(LIMBS - 1)
        // The bits from 256 on: `over` times 2^256, which is `over` times the complement mod m.
        val over = last ushr TOP_BITS
        // What goes to the next limb does not depend on what came from the one before. So the
        // processor can compute several limbs at a time, and a limb can end up above 2^26 - 1.
        var fromBefore = 0
        for (index in 0 until LIMBS - 1) {
            val column = limb(index) + over * complement[index]
            limbs[index] = (column and LIMB_MASK) + fromBefore
            fromBefore = column ushr LIMB_BITS
        }
        limbs[LIMBS - 1] = (last and TOP_MASK) + fromBefore
    }

    /** Sets this to a·b. */
    fun setToProduct(a: E, b: E) {
        multiply(a.limbs, b.limbs, limbs)
    }

    /** Sets this to a². */
    fun setToSquare(a: E) {
        square(a.limbs, limbs)
    }

    /** Sets this to 1/a, and to 0 when a is 0. */
    fun setToInverse(a: E) {
        setToPower(a, modulus.inverseExponent)
    }

    /**
     * Sets this to a^e, where [exponent] holds e in 32 bytes with the highest first.
     *
     * The array indices that it reads depend on the exponent, so the exponent must not be a secret.
     * The first four bits of the exponent must not all be 0.
     */
    protected fun setToPower(a: E, exponent: ByteArray) {
        // powers[i] is a^i. It has no a^0.
        val powers = Array(16) { IntArray(LIMBS) }
        a.limbs.copyInto(powers[1])
        for (index in 2..15) multiply(powers[index - 1], powers[1], powers[index])

        for (index in 0 until 2 * exponent.size) {
            val digit = (exponent[index / 2].toInt() ushr (if (index % 2 == 0) 4 else 0)) and 0xf
            if (index == 0) {
                powers[digit].copyInto(limbs)
            } else {
                repeat(4) { square(limbs, limbs) }
                if (digit != 0) multiply(limbs, powers[digit], limbs)
            }
        }
        // From a power of a secret number, that number can be computed.
        for (power in powers) power.fill(0)
    }

    /**
     * Sets this to the square root of a that is a square itself, and returns 1. When a has no
     * square root, it returns 0, and this is not a root of a.
     *
     * @param exponent (m + 1)/4 in 32 bytes, for a modulus m with m mod 4 = 3
     */
    protected fun setToSquareRoot(a: E, exponent: ByteArray): Int {
        // This object can be a itself.
        val number = a.limbs.copyOf()
        setToPower(a, exponent)
        val squareOfRoot = IntArray(LIMBS)
        square(limbs, squareOfRoot)
        val isRoot = areEqual(squareOfRoot, number)
        number.fill(0)
        squareOfRoot.fill(0)
        return isRoot
    }

    /** Whether this and [other] are the same number: 1 or 0. */
    fun isEqualTo(other: E): Int = areEqual(limbs, other.limbs)

    private fun areEqual(a: IntArray, b: IntArray): Int {
        // The difference is 0 mod m exactly when the two are equal.
        val difference = IntArray(LIMBS)
        for (index in difference.indices) difference[index] = a[index] + modulus.fourTimes[index] - b[index]
        modulus.carry(difference)
        return isZeroAndClear(difference)
    }

    /** Whether this is 0: 1 or 0. */
    fun isZero(): Int = isZeroAndClear(limbs.copyOf())

    /** Whether this is odd, as a number from 0 to m - 1: 1 or 0. */
    fun isOdd(): Int {
        val number = toNumber()
        val isOdd = number[0] and 1
        number.fill(0)
        return isOdd
    }

    /** This number, from 0 to m - 1, as 32 bytes with the highest first. */
    fun toBytes(): ByteArray {
        val number = toNumber()
        val bytes = writeBytes(number)
        number.fill(0)
        return bytes
    }

    /** Overwrites this number with 0. */
    fun clear() {
        limbs.fill(0)
    }

    /**
     * Sets this to the number in the 32 bytes from [offset], which start with the highest, mod m.
     * Returns 1 when the number is below m, and 0 otherwise.
     */
    protected fun setToBytes(bytes: ByteArray, offset: Int): Int {
        readBytes(bytes, offset, limbs)
        val isNotBelow = modulus.subtractMultiples(limbs)
        multiply(limbs, modulus.squareOfScale, limbs)
        return 1 - isNotBelow
    }

    /** The limbs of this number itself, from 0 to m - 1. The caller clears the array. */
    private fun toNumber(): IntArray {
        val number = IntArray(LIMBS)
        number[0] = 1
        multiply(limbs, number, number)
        reduce(number)
        return number
    }

    /** Whether [number] is 0 mod m: 1 or 0. It overwrites the array with 0. */
    private fun isZeroAndClear(number: IntArray): Int {
        reduce(number)
        var bits = 0
        for (limb in number) bits = bits or limb
        number.fill(0)
        // bits is below 2^26, so bits - 1 is negative only for 0.
        return (bits - 1) ushr 31
    }

    /** Brings [number], which is within the bounds of [limbs], to its remainder mod m, from 0 to m - 1. */
    private fun reduce(number: IntArray) {
        modulus.carry(number)
        modulus.subtractMultiples(number)
    }
}
