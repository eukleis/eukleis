package dev.eukleis.ciphers.aes

private const val BLOCK_SIZE = 16

/**
 * The key of GHASH, in the form that [addBlocks] reads.
 *
 * An object never changes, so several threads can use it at the same time.
 *
 * @param block the 16 bytes that NIST SP 800-38D calls H
 */
internal class GhashKey(block: ByteArray) {
    val words: Words = ghashKeyWords(block)
}

/**
 * GHASH, which section 6.4 of NIST SP 800-38D defines, for texts whose parts end with a whole block.
 *
 * GHASH takes a block as a polynomial over the field with two elements, with the first bit as the
 * coefficient of x^0. It adds a block to the sum, and multiplies the sum by the key modulo
 * x^128 + x^7 + x^2 + x + 1.
 *
 * Fast software takes multiples of the key from a table, at places that depend on the sum. The
 * time of such reads can tell the key. This code has no table: [multiplyPolynomials] makes the
 * products from multiplications of numbers. No branch and no address depends on the numbers. The
 * time can still depend on them on a processor that does not multiply in constant time.
 * https://www.bearssl.org/ctmul.html lists processors, and has no answer for 64-bit ARM.
 */
internal class Ghash(private val key: GhashKey) {
    /** The sum as a number of 128 bits, lowest word first. The first bit of the block is the highest one. */
    private val sum = Words(128 / wordSize)

    /** Adds the bytes of [data] before [endIndex] to the text, and then zeros up to the end of a block. */
    fun update(data: ByteArray, endIndex: Int = data.size) {
        val rest = endIndex % BLOCK_SIZE
        val whole = endIndex - rest
        addBlocks(sum, key.words, data, whole)
        if (rest > 0) {
            val last = ByteArray(BLOCK_SIZE)
            data.copyInto(last, 0, whole, endIndex)
            addBlocks(sum, key.words, last, BLOCK_SIZE)
        }
    }

    /** Ends the text and returns the 16 bytes of its hash. Overwrites the sum with zeros. */
    fun digest(): ByteArray {
        val result = ByteArray(BLOCK_SIZE)
        for (index in 0 until sum.size) {
            result.writeWordBE(BLOCK_SIZE - (index + 1) * (wordSize / 8), sum[index])
        }
        sum.clear()
        return result
    }
}

/** The numbers that [addBlocks] needs for the key in the 16 bytes of [block]. */
internal expect fun ghashKeyWords(block: ByteArray): Words

/**
 * For each block of [data] before [endIndex], a multiple of 16: adds it to [sum], and multiplies
 * the sum by the key. [key] is a result of [ghashKeyWords].
 */
internal expect fun addBlocks(sum: Words, key: Words, data: ByteArray, endIndex: Int)

/**
 * The low half of the product of two polynomials. Bit i of a word is the coefficient of x^i.
 *
 * A multiplication of numbers adds the same products of bits, but it carries. So each factor here
 * keeps only every fourth bit of a word. The products of bits then meet at every fourth place, and
 * their sum has the three places above it for its carries. That is enough for a sum up to 15. A
 * sum of 16 comes up only at the highest of those places, and its carry leaves the word.
 *
 * This function and the use of [reverseBits] for the high half follow BearSSL by Thomas Pornin. He
 * describes the method on https://www.bearssl.org/constanttime.html#ghash-for-gcm.
 */
internal fun multiplyPolynomials(x: Word, y: Word): Word {
    val mask0 = repeated(0x11)
    val mask1 = repeated(0x22)
    val mask2 = repeated(0x44)
    val mask3 = repeated(0x88)
    val x0 = x and mask0
    val x1 = x and mask1
    val x2 = x and mask2
    val x3 = x and mask3
    val y0 = y and mask0
    val y1 = y and mask1
    val y2 = y and mask2
    val y3 = y and mask3
    val z0 = (x0 * y0) xor (x1 * y3) xor (x2 * y2) xor (x3 * y1)
    val z1 = (x0 * y1) xor (x1 * y0) xor (x2 * y3) xor (x3 * y2)
    val z2 = (x0 * y2) xor (x1 * y1) xor (x2 * y0) xor (x3 * y3)
    val z3 = (x0 * y3) xor (x1 * y2) xor (x2 * y1) xor (x3 * y0)
    return (z0 and mask0) or (z1 and mask1) or (z2 and mask2) or (z3 and mask3)
}

/**
 * The bits of [word] in the opposite order.
 *
 * With both factors reversed, [multiplyPolynomials] gives the high half of the product: the
 * reversed result is the product divided by x^([wordSize] - 1).
 */
internal fun reverseBits(word: Word): Word {
    val everySecondBit = repeated(0x55)
    val everySecondPair = repeated(0x33)
    val everySecondHalf = repeated(0x0f)
    val pairs = ((word and everySecondBit) shl 1) or ((word ushr 1) and everySecondBit)
    val halves = ((pairs and everySecondPair) shl 2) or ((pairs ushr 2) and everySecondPair)
    return reverseBytes(((halves and everySecondHalf) shl 4) or ((halves ushr 4) and everySecondHalf))
}
