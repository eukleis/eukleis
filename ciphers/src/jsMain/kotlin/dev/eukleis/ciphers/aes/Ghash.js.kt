package dev.eukleis.ciphers.aes

/** How many numbers [ghashKeyWords] has for the key, and again for the key reversed. */
private const val FACTORS = 9

// The nine factors of multiply for the key, and then those for its four words reversed
internal actual fun ghashKeyWords(block: ByteArray): IntArray {
    val words = IntArray(2 * FACTORS)
    for (index in 0 until 4) {
        words[index] = block.readWordBE(12 - 4 * index)
        words[FACTORS + index] = reverseBits(words[index])
    }
    for (start in intArrayOf(0, FACTORS)) {
        words[start + 4] = words[start] xor words[start + 1]
        words[start + 5] = words[start + 2] xor words[start + 3]
        words[start + 6] = words[start] xor words[start + 2]
        words[start + 7] = words[start + 1] xor words[start + 3]
        words[start + 8] = words[start + 6] xor words[start + 7]
    }
    return words
}

internal actual fun addBlocks(sum: IntArray, key: IntArray, data: ByteArray, endIndex: Int) {
    if (endIndex == 0) return
    // The low and the high halves of the products of two words
    val low = IntArray(7)
    val high = IntArray(7)
    var y0 = sum[0]
    var y1 = sum[1]
    var y2 = sum[2]
    var y3 = sum[3]
    var at = 0
    while (at < endIndex) {
        y3 = y3 xor data.readWordBE(at)
        y2 = y2 xor data.readWordBE(at + 4)
        y1 = y1 xor data.readWordBE(at + 8)
        y0 = y0 xor data.readWordBE(at + 12)
        multiply(y0, y1, y2, y3, key, 0, low)
        multiply(reverseBits(y0), reverseBits(y1), reverseBits(y2), reverseBits(y3), key, FACTORS, high)

        // The first bit of a block is the highest one here, so the product of two blocks comes out
        // one place too low, and this doubles it. The low halves move up by one bit. The high
        // halves are doubled already: reverseBits gives the product divided by x^31, not by x^32.
        val z0 = low[0] shl 1
        var z1 = (low[1] shl 1) xor reverseBits(high[0])
        var z2 = (low[2] shl 1) xor reverseBits(high[1])
        var z3 = (low[3] shl 1) xor reverseBits(high[2])
        var z4 = (low[4] shl 1) xor reverseBits(high[3])
        var z5 = (low[5] shl 1) xor reverseBits(high[4])
        var z6 = (low[6] shl 1) xor reverseBits(high[5])
        var z7 = reverseBits(high[6])

        // The low 128 bits stand for x^128 and higher powers. x^128 is x^7 + x^2 + x + 1.
        z3 = z3 xor lowPart(z0)
        z4 = z4 xor highPart(z0) xor lowPart(z1)
        z5 = z5 xor highPart(z1) xor lowPart(z2)
        z6 = z6 xor highPart(z2) xor lowPart(z3)
        z7 = z7 xor highPart(z3)
        y0 = z4
        y1 = z5
        y2 = z6
        y3 = z7
        at += 16
    }
    sum[0] = y0
    sum[1] = y1
    sum[2] = y2
    sum[3] = y3
    low.fill(0)
    high.fill(0)
}

/** What [word] adds to the word three places up, when x^128 becomes x^7 + x^2 + x + 1. */
private fun lowPart(word: Int): Int = (word shl 31) xor (word shl 30) xor (word shl 25)

/** What [word] adds to the word four places up. */
private fun highPart(word: Int): Int = word xor (word ushr 1) xor (word ushr 2) xor (word ushr 7)

/**
 * For each sum i + j of two places, adds the low halves of the products of word i of a and word j of
 * the key, and writes the seven results to [result]. With the method of Karatsuba, used twice, that
 * takes 9 multiplications in place of 16. The factors of the key start at [start].
 */
private fun multiply(a0: Int, a1: Int, a2: Int, a3: Int, key: IntArray, start: Int, result: IntArray) {
    // The lower two words, and the upper two
    val p0 = multiplyPolynomials(a0, key[start])
    val p1 = multiplyPolynomials(a1, key[start + 1])
    val p01 = multiplyPolynomials(a0 xor a1, key[start + 4]) xor p0 xor p1
    val p2 = multiplyPolynomials(a2, key[start + 2])
    val p3 = multiplyPolynomials(a3, key[start + 3])
    val p23 = multiplyPolynomials(a2 xor a3, key[start + 5]) xor p2 xor p3
    // The sum of the lower and the upper two
    val b0 = a0 xor a2
    val b1 = a1 xor a3
    val s0 = multiplyPolynomials(b0, key[start + 6])
    val s1 = multiplyPolynomials(b1, key[start + 7])
    val s01 = multiplyPolynomials(b0 xor b1, key[start + 8]) xor s0 xor s1

    result[0] = p0
    result[1] = p01
    result[2] = p1 xor s0 xor p0 xor p2
    result[3] = s01 xor p01 xor p23
    result[4] = p2 xor s1 xor p1 xor p3
    result[5] = p23
    result[6] = p3
}
