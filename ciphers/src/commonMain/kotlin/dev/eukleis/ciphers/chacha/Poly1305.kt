@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.ciphers.TAG_SIZE
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntLE

/**
 * Poly1305, which section 2.5 of RFC 8439 defines, for texts whose parts end with a whole block.
 *
 * The accumulator is a number mod p = 2^130 - 5. It is split into six limbs of 22 bits, each in a
 * `Double`: the number is h0 + h1·2^22 + h2·2^44 + h3·2^66 + h4·2^88 + h5·2^110. A `Double` holds
 * every whole number up to 2^53, and no sum of products here reaches that. This one form is fast
 * on each target. With products of 64 bits, JS takes 25 times as long, because it has to put
 * each of them together from parts.
 *
 * The time does not depend on the numbers. They are whole numbers, and a processor needs longer
 * only for numbers much closer to 0 than 1 is.
 *
 * @param key at least 32 bytes, of which Poly1305 uses the first 32: r, then s. One key is for
 * one text.
 */
internal class Poly1305(key: ByteArray) {
    /** r as six limbs. The RFC wants some of its bits to be 0. */
    private val r = limbs(
        key.readIntLE(0) and 0x0fffffff,
        key.readIntLE(4) and 0x0ffffffc,
        key.readIntLE(8) and 0x0ffffffc,
        key.readIntLE(12) and 0x0ffffffc,
    )

    private val s = IntArray(4) { key.readIntLE(16 + 4 * it) }

    /** The accumulator. Between two blocks, each limb is from -2^22 to 2^22. */
    private val h = DoubleArray(6)

    /** Adds the bytes of [data] before [endIndex] to the text, and then zeros up to the end of a block. */
    fun update(data: ByteArray, endIndex: Int = data.size) {
        val rest = endIndex % BLOCK
        val whole = endIndex - rest
        val paired = if (processesBlockPairs && whole >= MIN_SIZE_FOR_PAIRS) whole - whole % (2 * BLOCK) else 0
        if (paired > 0) addPairs(data, paired)
        addBlocks(h, data, paired, whole)
        if (rest > 0) {
            val last = ByteArray(BLOCK)
            data.copyInto(last, 0, whole, endIndex)
            addBlocks(h, last, 0, BLOCK)
        }
    }

    /** Ends the text and returns its tag. Overwrites r, s and the accumulator with zeros. */
    fun digest(): ByteArray {
        // toInt compares each number with the range of an Int. All limbs are inside it, so the
        // outcome says nothing about them.
        val limbs = IntArray(6) { h[it].toInt() }
        // Each pass takes a multiple of 2^130 out of the number, and the next one adds 5 for each.
        // The multiple is from -3 to 2 in the first pass, from -1 to 1 in the second one, and 0 in
        // the third one.
        var multiple = 0
        repeat(3) { multiple = carry(limbs, 5 * multiple) }
        // Now the number is below 2^130. It is p or more when adding 5 gives 2^130 or more. The
        // number minus p is then the number plus 5, without the bit for 2^130.
        val sum = limbs.copyOf()
        val isPOrMore = carry(sum, 5)
        carry(limbs, 5 * isPOrMore)

        // The lowest 128 bits, plus s
        val words = intArrayOf(
            limbs[0] or (limbs[1] shl 22),
            (limbs[1] ushr 10) or (limbs[2] shl 12),
            (limbs[2] ushr 20) or (limbs[3] shl 2) or (limbs[4] shl 24),
            (limbs[4] ushr 8) or (limbs[5] shl 14),
        )
        val tag = ByteArray(TAG_SIZE)
        var half = 0
        for (index in 0 until 8) {
            val shift = 16 * (index % 2)
            half = (half ushr 16) + ((words[index / 2] ushr shift) and 0xffff) + ((s[index / 2] ushr shift) and 0xffff)
            tag[2 * index] = half.toByte()
            tag[2 * index + 1] = (half ushr 8).toByte()
        }

        r.fill(0.0)
        s.fill(0)
        h.fill(0.0)
        limbs.fill(0)
        sum.fill(0)
        words.fill(0)
        return tag
    }

    /**
     * Sets h to ((h + a) · r + b) · r mod p for each two blocks a and b of [data] before
     * [endIndex], a multiple of 32.
     *
     * It computes (h + a) · r² + b · r. A processor can compute the two products next to each
     * other, and one reduction is enough for both.
     */
    private fun addPairs(data: ByteArray, endIndex: Int) {
        // addBlocks adds 2^128 to a block of zeros, so it makes ((r - 2^128) + 2^128) · r of this.
        val square = r.copyOf()
        square[5] -= BIT_128.toDouble()
        addBlocks(square, ByteArray(BLOCK), 0, BLOCK)

        val r0 = r[0]
        val r1 = r[1]
        val r2 = r[2]
        val r3 = r[3]
        val r4 = r[4]
        val r5 = r[5]
        val s1 = 20 * r1
        val s2 = 20 * r2
        val s3 = 20 * r3
        val s4 = 20 * r4
        val s5 = 20 * r5
        val q0 = square[0]
        val q1 = square[1]
        val q2 = square[2]
        val q3 = square[3]
        val q4 = square[4]
        val q5 = square[5]
        val t1 = 20 * q1
        val t2 = 20 * q2
        val t3 = 20 * q3
        val t4 = 20 * q4
        val t5 = 20 * q5
        square.fill(0.0)
        var h0 = h[0]
        var h1 = h[1]
        var h2 = h[2]
        var h3 = h[3]
        var h4 = h[4]
        var h5 = h[5]

        var at = 0
        while (at < endIndex) {
            limbsOfBlock(data, at) { a0, a1, a2, a3, a4, a5 ->
                h0 += a0
                h1 += a1
                h2 += a2
                h3 += a3
                h4 += a4
                h5 += a5
            }
            limbsOfBlock(data, at + BLOCK) { b0, b1, b2, b3, b4, b5 ->
                // Below 2^53: the first six products are below 2^52, as in addBlocks, and the
                // limbs of b are below 2^22, so the other six are below 2^51.
                reduce(
                    h0 * q0 + h1 * t5 + h2 * t4 + h3 * t3 + h4 * t2 + h5 * t1 +
                        (b0 * r0 + b1 * s5 + b2 * s4 + b3 * s3 + b4 * s2 + b5 * s1),
                    h0 * q1 + h1 * q0 + h2 * t5 + h3 * t4 + h4 * t3 + h5 * t2 +
                        (b0 * r1 + b1 * r0 + b2 * s5 + b3 * s4 + b4 * s3 + b5 * s2),
                    h0 * q2 + h1 * q1 + h2 * q0 + h3 * t5 + h4 * t4 + h5 * t3 +
                        (b0 * r2 + b1 * r1 + b2 * r0 + b3 * s5 + b4 * s4 + b5 * s3),
                    h0 * q3 + h1 * q2 + h2 * q1 + h3 * q0 + h4 * t5 + h5 * t4 +
                        (b0 * r3 + b1 * r2 + b2 * r1 + b3 * r0 + b4 * s5 + b5 * s4),
                    h0 * q4 + h1 * q3 + h2 * q2 + h3 * q1 + h4 * q0 + h5 * t5 +
                        (b0 * r4 + b1 * r3 + b2 * r2 + b3 * r1 + b4 * r0 + b5 * s5),
                    h0 * q5 + h1 * q4 + h2 * q3 + h3 * q2 + h4 * q1 + h5 * q0 +
                        (b0 * r5 + b1 * r4 + b2 * r3 + b3 * r2 + b4 * r1 + b5 * r0),
                ) { l0, l1, l2, l3, l4, l5 ->
                    h0 = l0
                    h1 = l1
                    h2 = l2
                    h3 = l3
                    h4 = l4
                    h5 = l5
                }
            }
            at += 2 * BLOCK
        }
        h[0] = h0
        h[1] = h1
        h[2] = h2
        h[3] = h3
        h[4] = h4
        h[5] = h5
    }

    /**
     * Sets the number h in [accumulator] to (h + block) · r mod p for each block of [data] from
     * [startIndex] to the byte before [endIndex]. Both are multiples of 16.
     */
    private fun addBlocks(accumulator: DoubleArray, data: ByteArray, startIndex: Int, endIndex: Int) {
        val r0 = r[0]
        val r1 = r[1]
        val r2 = r[2]
        val r3 = r[3]
        val r4 = r[4]
        val r5 = r[5]
        // The product of two limbs whose weights multiply to 2^132 or more goes to a lower limb,
        // times 20, because 2^132 = 4 · 2^130 and 2^130 is 5 mod p.
        val s1 = 20 * r1
        val s2 = 20 * r2
        val s3 = 20 * r3
        val s4 = 20 * r4
        val s5 = 20 * r5
        var h0 = accumulator[0]
        var h1 = accumulator[1]
        var h2 = accumulator[2]
        var h3 = accumulator[3]
        var h4 = accumulator[4]
        var h5 = accumulator[5]

        // Not a range with a step: on macOS each one took about 40 ns, and a message needs several.
        var at = startIndex
        while (at < endIndex) {
            limbsOfBlock(data, at) { b0, b1, b2, b3, b4, b5 ->
                h0 += b0
                h1 += b1
                h2 += b2
                h3 += b3
                h4 += b4
                h5 += b5
            }
            // Below 2^52: six products of a limb below 2^23 and one below 20 · 2^22
            reduce(
                h0 * r0 + h1 * s5 + h2 * s4 + h3 * s3 + h4 * s2 + h5 * s1,
                h0 * r1 + h1 * r0 + h2 * s5 + h3 * s4 + h4 * s3 + h5 * s2,
                h0 * r2 + h1 * r1 + h2 * r0 + h3 * s5 + h4 * s4 + h5 * s3,
                h0 * r3 + h1 * r2 + h2 * r1 + h3 * r0 + h4 * s5 + h5 * s4,
                h0 * r4 + h1 * r3 + h2 * r2 + h3 * r1 + h4 * r0 + h5 * s5,
                h0 * r5 + h1 * r4 + h2 * r3 + h3 * r2 + h4 * r1 + h5 * r0,
            ) { l0, l1, l2, l3, l4, l5 ->
                h0 = l0
                h1 = l1
                h2 = l2
                h3 = l3
                h4 = l4
                h5 = l5
            }
            at += BLOCK
        }
        accumulator[0] = h0
        accumulator[1] = h1
        accumulator[2] = h2
        accumulator[3] = h3
        accumulator[4] = h4
        accumulator[5] = h5
    }

    /** Calls [use] with the six limbs of the block of [data] at [at] and of the bit after its 128 bits. */
    private inline fun limbsOfBlock(
        data: ByteArray,
        at: Int,
        use: (b0: Double, b1: Double, b2: Double, b3: Double, b4: Double, b5: Double) -> Unit,
    ) {
        val t0 = word(data, at)
        val t1 = word(data, at + 4)
        val t2 = word(data, at + 8)
        val t3 = word(data, at + 12)
        use(
            (t0 and MASK).toDouble(),
            (((t0 ushr 22) or (t1 shl 10)) and MASK).toDouble(),
            (((t1 ushr 12) or (t2 shl 20)) and MASK).toDouble(),
            ((t2 ushr 2) and MASK).toDouble(),
            (((t2 ushr 24) or (t3 shl 8)) and MASK).toDouble(),
            ((t3 ushr 14) or BIT_128).toDouble(),
        )
    }

    /**
     * Calls [set] with limbs from -2^22 to 2^22 of a number that is equal mod p to the one with the
     * limbs [d0] to [d5]. Those are from -2^53 to 2^53.
     */
    private inline fun reduce(
        d0: Double,
        d1: Double,
        d2: Double,
        d3: Double,
        d4: Double,
        d5: Double,
        set: (l0: Double, l1: Double, l2: Double, l3: Double, l4: Double, l5: Double) -> Unit,
    ) {
        // Each limb gives its multiple of 2^22 to the next one, and keeps -2^21 to 2^21.
        val c0 = (d0 + ROUND) - ROUND
        val c1 = (d1 + ROUND) - ROUND
        val c2 = (d2 + ROUND) - ROUND
        val c3 = (d3 + ROUND) - ROUND
        val c4 = (d4 + ROUND) - ROUND
        val c5 = (d5 + ROUND) - ROUND
        val e0 = d0 - c0 + c5 * (20 * INVERSE)
        val e1 = d1 - c1 + c0 * INVERSE
        val e2 = d2 - c2 + c1 * INVERSE
        val e3 = d3 - c3 + c2 * INVERSE
        val e4 = d4 - c4 + c3 * INVERSE
        val e5 = d5 - c5 + c4 * INVERSE

        // What came from the limb before is up to 2^36, so the same again.
        val f0 = (e0 + ROUND) - ROUND
        val f1 = (e1 + ROUND) - ROUND
        val f2 = (e2 + ROUND) - ROUND
        val f3 = (e3 + ROUND) - ROUND
        val f4 = (e4 + ROUND) - ROUND
        val f5 = (e5 + ROUND) - ROUND
        set(
            e0 - f0 + f5 * (20 * INVERSE),
            e1 - f1 + f0 * INVERSE,
            e2 - f2 + f1 * INVERSE,
            e3 - f3 + f2 * INVERSE,
            e4 - f4 + f3 * INVERSE,
            e5 - f5 + f4 * INVERSE,
        )
    }

    private companion object {
        /** The number of bytes in a block of the text. */
        const val BLOCK = 16

        /** From this number of bytes on, blocks in pairs save more time than r² costs. */
        const val MIN_SIZE_FOR_PAIRS = 128

        /** The bits of a limb. */
        const val MASK = 0x3fffff

        /** 2^128 in limb 5, whose weight is 2^110. */
        const val BIT_128 = 1 shl 18

        /**
         * 1.5 · 2^74. A `Double` of this size holds only multiples of 2^22, so adding this number
         * to a smaller one rounds the smaller one to such a multiple. Subtracting it again leaves
         * the multiple.
         */
        const val ROUND = 1.5 * 0x4000000000000000 * 0x1000

        /** 2^-22 */
        const val INVERSE = 1.0 / 0x400000

        /** The word of 4 bytes at [at]. readIntLE of core does the same, but checks its range again for each word. */
        fun word(data: ByteArray, at: Int): Int =
            (data[at].toInt() and 0xff) or
                ((data[at + 1].toInt() and 0xff) shl 8) or
                ((data[at + 2].toInt() and 0xff) shl 16) or
                (data[at + 3].toInt() shl 24)

        /** The limbs of the number of 128 bits whose words are [t0] to [t3], the lowest one first. */
        fun limbs(t0: Int, t1: Int, t2: Int, t3: Int): DoubleArray = doubleArrayOf(
            (t0 and MASK).toDouble(),
            (((t0 ushr 22) or (t1 shl 10)) and MASK).toDouble(),
            (((t1 ushr 12) or (t2 shl 20)) and MASK).toDouble(),
            ((t2 ushr 2) and MASK).toDouble(),
            (((t2 ushr 24) or (t3 shl 8)) and MASK).toDouble(),
            (t3 ushr 14).toDouble(),
        )

        /**
         * Adds [addend] to the number in [limbs]. Afterwards limbs 0 to 4 have 22 bits and limb 5
         * has 20, and the result is what is left: the multiple of 2^130, which can be below 0.
         */
        fun carry(limbs: IntArray, addend: Int): Int {
            var carry = addend
            for (index in 0 until 5) {
                val limb = limbs[index] + carry
                limbs[index] = limb and MASK
                carry = limb shr 22
            }
            val limb = limbs[5] + carry
            limbs[5] = limb and 0xfffff
            return limb shr 20
        }
    }
}
