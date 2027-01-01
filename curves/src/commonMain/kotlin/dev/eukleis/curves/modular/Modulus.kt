@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.curves.modular

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.hexToBytes
import dev.eukleis.core.maskOf

/**
 * A prime m, and the constants that [ModularInteger] derives from it. Either m or 2m is from
 * 2^256 - 2^225 to 2^256.
 *
 * The primes and the orders of secp256k1 and P-256 are all in that range. The prime 2^255 - 19 of
 * Curve25519 is half of a number in it. For that prime the operations work mod 2m, which keeps the
 * remainder mod m, and only [subtractMultiples] brings a number below m.
 *
 * A number is an array of [LIMBS] limbs with [LIMB_BITS] bits each, the lowest first. So the last
 * limb starts at bit 234.
 *
 * @param hex the 64 hex digits of m
 * @param shift the number s for which the multiplication of the numbers returns a·b/2^s mod m
 */
internal class Modulus(hex: String, shift: Int) {
    private val bytes = hexToBytes(hex)

    /** m */
    val limbs = IntArray(LIMBS).also { readBytes(bytes, 0, it) }

    /** k, which is 1 or 2, for the k·m in the range that the KDoc of the class gives. */
    private val factor = if (limbs[LAST] ushr (TOP_BITS - 1) == 1) 1 else 2

    /** 2^256 - m */
    private val complementOfPrime = complementOf(limbs)

    /** 2^256 - k·m. It is below 2^225, so its last limb is 0. */
    val complement = complementOf(multiple(factor))

    /**
     * 4m, with limbs that are each at least as large as the same limb of any [ModularInteger]:
     * from 2^27 - 2 in limbs 0 to 8, and about 2^24 or 2^23 in limb 9. So no limb of
     * `a + fourTimes - b` is negative.
     */
    val fourTimes = multiple(4).also {
        // 2^27 more in a limb is 2 less in the next one.
        for (index in 0 until LAST) {
            it[index] += 2 shl LIMB_BITS
            it[index + 1] -= 2
        }
    }

    /** -1/m mod 2^26 */
    val negativeInverse: Int = negativeInverseOf(limbs)

    /** 2^(2s) mod m. The multiplication turns x and this into x·2^s mod m. */
    val squareOfScale = IntArray(LIMBS).also {
        it[0] = 1
        repeat(2 * shift) { _ ->
            for (index in it.indices) it[index] *= 2
            carry(it)
            subtractMultiples(it)
        }
    }

    /** m - 2, as 32 bytes. a^(m - 2) is 1/a mod m, because m is a prime. */
    val inverseExponent = bytes.copyOf().also {
        // No borrow: the last byte of each of the five primes is above 2.
        it[it.lastIndex] = (it.last() - 2).toByte()
    }

    /** The limbs of [times]·m. All but the last are below 2^26. */
    private fun multiple(times: Int): IntArray {
        var carry = 0
        return IntArray(LIMBS) { index ->
            val limb = times * limbs[index] + carry
            carry = limb ushr LIMB_BITS
            if (index == LAST) limb else limb and LIMB_MASK
        }
    }

    /**
     * Brings [number] below 2^256 + 2^239 and its limbs 0 to 8 below 2^26, without changing its
     * remainder mod m.
     *
     * Each limb has to be from 0 to 2^30, and the last one below 2^25. Then `over` is at most 7,
     * a sum in the loop is below 2^31, and a carry is below 2^5.
     */
    fun carry(number: IntArray) {
        // The bits from 256 on: `over` times 2^256, which is `over` times the complement mod k·m.
        val over = number[LAST] ushr TOP_BITS
        number[LAST] = number[LAST] and TOP_MASK
        var carry = 0
        for (index in 0 until LAST) {
            val limb = number[index] + over * complement[index] + carry
            number[index] = limb and LIMB_MASK
            carry = limb ushr LIMB_BITS
        }
        number[LAST] += carry
    }

    /**
     * Brings [number], which is below 2^256 + 2^239, to its remainder mod m. Returns 1 when it was m
     * or more, and 0 otherwise. The limbs 0 to 8 have to be below 2^26.
     */
    fun subtractMultiples(number: IntArray): Int {
        // The number is below 2k·m, so this brings it below k·m.
        val isNotBelow = subtractIfNotBelow(number, complement)
        return if (factor == 1) isNotBelow else isNotBelow or subtractIfNotBelow(number, complementOfPrime)
    }
}

/** -1/m mod 2^26, for an odd number m with the limbs [modulus] */
internal fun negativeInverseOf(modulus: IntArray): Int {
    // Each step doubles the number of correct low bits. An odd number is its own inverse mod 8.
    var inverse = modulus[0]
    repeat(4) { inverse *= 2 - modulus[0] * inverse }
    return -inverse and LIMB_MASK
}

/** 2^256 - [number], for a number below 2^256 that is not a multiple of 4. */
internal fun complementOf(number: IntArray): IntArray {
    // The bits of the number the other way round are 2^256 - 1 - number. Adding 1 carries nothing
    // out of the lowest limb, because the lowest two bits of the number are not both 0.
    val complement = IntArray(LIMBS) { number[it].inv() and if (it == LAST) TOP_MASK else LIMB_MASK }
    complement[0]++
    return complement
}

/**
 * Subtracts a number x from [number], which is below 2^256 + x, when it is x or more. Returns 1
 * then, and 0 otherwise. [complement] is 2^256 - x.
 */
internal fun subtractIfNotBelow(number: IntArray, complement: IntArray): Int {
    // number - x + 2^256 has the bit 256 exactly when number is x or more.
    val difference = IntArray(LIMBS)
    var carry = 0
    for (index in difference.indices) {
        val limb = number[index] + complement[index] + carry
        difference[index] = limb and LIMB_MASK
        carry = limb ushr LIMB_BITS
    }
    val isNotBelow = difference[LAST] ushr TOP_BITS
    difference[LAST] = difference[LAST] and TOP_MASK

    val mask = maskOf(isNotBelow)
    for (index in number.indices) {
        number[index] = number[index] xor (mask and (number[index] xor difference[index]))
    }
    difference.fill(0)
    return isNotBelow
}

/** The number of limbs of a number. */
internal const val LIMBS = 10

/** The number of bits of a limb. */
internal const val LIMB_BITS = 26

/** The bits of a limb. */
internal const val LIMB_MASK = (1 shl LIMB_BITS) - 1

/** The index of the last limb. */
private const val LAST = LIMBS - 1

/** The number of bits that a number below 2^256 has in its last limb. */
internal const val TOP_BITS = 256 - LAST * LIMB_BITS

/** Those bits. */
internal const val TOP_MASK = (1 shl TOP_BITS) - 1

/** The number of bytes of a number below 2^256. */
internal const val BYTES = 32

/** Writes the limbs of the number in the 32 bytes from [offset], which start with the highest, to [number]. */
internal fun readBytes(bytes: ByteArray, offset: Int, number: IntArray) {
    // Kotlin/JS does not check array indices.
    if (offset < 0 || offset > bytes.size - BYTES) {
        throw IndexOutOfBoundsException("$BYTES bytes at offset $offset do not fit in an array of ${bytes.size} bytes")
    }
    number.fill(0)
    for (index in 0 until BYTES) {
        val byte = bytes[offset + BYTES - 1 - index].toInt() and 0xff
        val limb = 8 * index / LIMB_BITS
        val shift = 8 * index % LIMB_BITS
        number[limb] = number[limb] or ((byte shl shift) and LIMB_MASK)
        // The bits of the byte that are in the next limb.
        if (shift > LIMB_BITS - 8) number[limb + 1] = byte ushr (LIMB_BITS - shift)
    }
}

/** The 32 bytes of [number], which is below 2^256 and has limbs below 2^26, with the highest byte first. */
internal fun writeBytes(number: IntArray): ByteArray {
    val bytes = ByteArray(BYTES)
    for (index in bytes.indices) {
        val limb = 8 * index / LIMB_BITS
        val shift = 8 * index % LIMB_BITS
        var byte = number[limb] ushr shift
        if (shift > LIMB_BITS - 8) byte = byte or (number[limb + 1] shl (LIMB_BITS - shift))
        bytes[BYTES - 1 - index] = byte.toByte()
    }
    return bytes
}
