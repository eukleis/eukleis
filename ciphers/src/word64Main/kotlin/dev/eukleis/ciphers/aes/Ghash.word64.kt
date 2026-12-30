package dev.eukleis.ciphers.aes

// The key as two words, lowest first, and their sum. Then the same for the two words reversed.
internal actual fun ghashKeyWords(block: ByteArray): LongArray {
    val low = block.readWordBE(8)
    val high = block.readWordBE(0)
    val lowReversed = reverseBits(low)
    val highReversed = reverseBits(high)
    return longArrayOf(low, high, low xor high, lowReversed, highReversed, lowReversed xor highReversed)
}

internal actual fun addBlocks(sum: LongArray, key: LongArray, data: ByteArray, endIndex: Int) {
    val key0 = key[0]
    val key1 = key[1]
    val key01 = key[2]
    val reversedKey0 = key[3]
    val reversedKey1 = key[4]
    val reversedKey01 = key[5]
    var y0 = sum[0]
    var y1 = sum[1]
    var at = 0
    while (at < endIndex) {
        y1 = y1 xor data.readWordBE(at)
        y0 = y0 xor data.readWordBE(at + 8)

        // The low halves of the products of two words. With the method of Karatsuba, three
        // multiplications give all four products: (y0 + y1)(k0 + k1) has the two in the middle.
        val low0 = multiplyPolynomials(y0, key0)
        val low2 = multiplyPolynomials(y1, key1)
        val low1 = multiplyPolynomials(y0 xor y1, key01) xor low0 xor low2
        // The high halves, reversed
        val r0 = reverseBits(y0)
        val r1 = reverseBits(y1)
        val high0 = multiplyPolynomials(r0, reversedKey0)
        val high2 = multiplyPolynomials(r1, reversedKey1)
        val high1 = multiplyPolynomials(r0 xor r1, reversedKey01) xor high0 xor high2

        // The first bit of a block is the highest one here, so the product of two blocks comes out
        // one place too low, and this doubles it. The low halves move up by one bit. The high
        // halves are doubled already: reverseBits gives the product divided by x^63, not by x^64.
        val z0 = low0 shl 1
        var z1 = (low1 shl 1) xor reverseBits(high0)
        var z2 = (low2 shl 1) xor reverseBits(high1)
        var z3 = reverseBits(high2)

        // The low 128 bits stand for x^128 and higher powers. x^128 is x^7 + x^2 + x + 1.
        z1 = z1 xor (z0 shl 63) xor (z0 shl 62) xor (z0 shl 57)
        z2 = z2 xor z0 xor (z0 ushr 1) xor (z0 ushr 2) xor (z0 ushr 7)
        z2 = z2 xor (z1 shl 63) xor (z1 shl 62) xor (z1 shl 57)
        z3 = z3 xor z1 xor (z1 ushr 1) xor (z1 ushr 2) xor (z1 ushr 7)
        y0 = z2
        y1 = z3
        at += 16
    }
    sum[0] = y0
    sum[1] = y1
}
