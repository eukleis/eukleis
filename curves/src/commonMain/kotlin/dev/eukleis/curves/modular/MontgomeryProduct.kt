package dev.eukleis.curves.modular

/** [montgomeryProduct] returns a·b/2^260 mod m. */
internal const val MONTGOMERY_SHIFT = LIMBS * LIMB_BITS

/**
 * Writes a·b/2^260 mod m to [result], for the modulus m that the other arguments describe.
 *
 * This is the interleaved Montgomery multiplication, with columns that hold up to 58 bits so that
 * it carries only from the lowest one. Each of the ten steps adds a times one limb of b, then
 * adds the multiple q·m that makes the lowest limb 0, and drops that limb.
 *
 * [quotient] gets the lowest column and returns q, from 0 to 2^26 - 1. Only the low 26 bits of
 * its argument count. [m0] to [m9] return q times one limb of m. The limbs of m can be negative
 * here, which lets a modulus with few bits set have mostly zeros. The compiler copies all of them
 * into the place of the call.
 *
 * Bounds: a and b have limbs from 0 to 2^26 + 15 and are below 2^256 + 2^255. Then the result is
 * below 2^256 + 2^254, and its limbs 0 to 8 are below 2^26. A column gets at most ten products of a
 * and b, ten of q and m, each below 2^53 in size, and one carry. That is below 2^58 in size, and
 * a `Long` holds 63 bits.
 *
 * [result] can be the same array as [a] or [b].
 */
internal inline fun montgomeryProduct(
    a: IntArray,
    b: IntArray,
    result: IntArray,
    quotient: (Int) -> Int,
    m0: (Long) -> Long,
    m1: (Long) -> Long,
    m2: (Long) -> Long,
    m3: (Long) -> Long,
    m4: (Long) -> Long,
    m5: (Long) -> Long,
    m6: (Long) -> Long,
    m7: (Long) -> Long,
    m8: (Long) -> Long,
    m9: (Long) -> Long,
) {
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

    var c0 = 0L
    var c1 = 0L
    var c2 = 0L
    var c3 = 0L
    var c4 = 0L
    var c5 = 0L
    var c6 = 0L
    var c7 = 0L
    var c8 = 0L

    for (index in 0 until LIMBS) {
        val limb = b[index].toLong()
        val lowest = c0 + a0 * limb
        val q = quotient(lowest.toInt()).toLong()
        c0 = c1 + a1 * limb + m1(q) + ((lowest + m0(q)) shr LIMB_BITS)
        c1 = c2 + a2 * limb + m2(q)
        c2 = c3 + a3 * limb + m3(q)
        c3 = c4 + a4 * limb + m4(q)
        c4 = c5 + a5 * limb + m5(q)
        c5 = c6 + a6 * limb + m6(q)
        c6 = c7 + a7 * limb + m7(q)
        c7 = c8 + a8 * limb + m8(q)
        c8 = a9 * limb + m9(q)
    }

    // A column can be negative, but the number is not. `shr` rounds down, so each limb below is
    // from 0 to 2^26 - 1.
    c1 += c0 shr LIMB_BITS
    c2 += c1 shr LIMB_BITS
    c3 += c2 shr LIMB_BITS
    c4 += c3 shr LIMB_BITS
    c5 += c4 shr LIMB_BITS
    c6 += c5 shr LIMB_BITS
    c7 += c6 shr LIMB_BITS
    c8 += c7 shr LIMB_BITS
    result[0] = c0.toInt() and LIMB_MASK
    result[1] = c1.toInt() and LIMB_MASK
    result[2] = c2.toInt() and LIMB_MASK
    result[3] = c3.toInt() and LIMB_MASK
    result[4] = c4.toInt() and LIMB_MASK
    result[5] = c5.toInt() and LIMB_MASK
    result[6] = c6.toInt() and LIMB_MASK
    result[7] = c7.toInt() and LIMB_MASK
    result[8] = c8.toInt() and LIMB_MASK
    result[9] = (c8 shr LIMB_BITS).toInt()
}

/** [montgomeryProduct] for any [modulus]. */
internal fun montgomeryProduct(a: IntArray, b: IntArray, result: IntArray, modulus: Modulus) {
    val inverse = modulus.negativeInverse
    val limb0 = modulus.limbs[0].toLong()
    val limb1 = modulus.limbs[1].toLong()
    val limb2 = modulus.limbs[2].toLong()
    val limb3 = modulus.limbs[3].toLong()
    val limb4 = modulus.limbs[4].toLong()
    val limb5 = modulus.limbs[5].toLong()
    val limb6 = modulus.limbs[6].toLong()
    val limb7 = modulus.limbs[7].toLong()
    val limb8 = modulus.limbs[8].toLong()
    val limb9 = modulus.limbs[9].toLong()

    montgomeryProduct(
        a, b, result,
        quotient = { it * inverse and LIMB_MASK },
        m0 = { it * limb0 },
        m1 = { it * limb1 },
        m2 = { it * limb2 },
        m3 = { it * limb3 },
        m4 = { it * limb4 },
        m5 = { it * limb5 },
        m6 = { it * limb6 },
        m7 = { it * limb7 },
        m8 = { it * limb8 },
        m9 = { it * limb9 },
    )
}
