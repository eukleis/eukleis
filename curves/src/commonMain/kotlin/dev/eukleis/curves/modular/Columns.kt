package dev.eukleis.curves.modular

// The products of a modulus that is so close to a power of two that its multiplication needs no
// Montgomery form. What to do with the columns depends on the modulus. The compiler copies these
// functions and the code that gets the columns into the place of the call.

/**
 * Multiplies a by b, and calls [reduce] with the columns of the product, which is
 * c0 + c1·2^26 + c2·2^52 + ... + c18·2^468.
 *
 * The arrays keep to the bounds of [ModularInteger.limbs]. Then a column is below 2^56, and c18 is
 * below 2^45.
 */
internal inline fun columnsOfProduct(
    a: IntArray,
    b: IntArray,
    reduce: (
        c0: Long, c1: Long, c2: Long, c3: Long, c4: Long, c5: Long, c6: Long, c7: Long, c8: Long, c9: Long,
        c10: Long, c11: Long, c12: Long, c13: Long, c14: Long, c15: Long, c16: Long, c17: Long, c18: Long,
    ) -> Unit,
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
    val b0 = b[0].toLong()
    val b1 = b[1].toLong()
    val b2 = b[2].toLong()
    val b3 = b[3].toLong()
    val b4 = b[4].toLong()
    val b5 = b[5].toLong()
    val b6 = b[6].toLong()
    val b7 = b[7].toLong()
    val b8 = b[8].toLong()
    val b9 = b[9].toLong()

    reduce(
        a0 * b0,
        a0 * b1 + a1 * b0,
        a0 * b2 + a1 * b1 + a2 * b0,
        a0 * b3 + a1 * b2 + a2 * b1 + a3 * b0,
        a0 * b4 + a1 * b3 + a2 * b2 + a3 * b1 + a4 * b0,
        a0 * b5 + a1 * b4 + a2 * b3 + a3 * b2 + a4 * b1 + a5 * b0,
        a0 * b6 + a1 * b5 + a2 * b4 + a3 * b3 + a4 * b2 + a5 * b1 + a6 * b0,
        a0 * b7 + a1 * b6 + a2 * b5 + a3 * b4 + a4 * b3 + a5 * b2 + a6 * b1 + a7 * b0,
        a0 * b8 + a1 * b7 + a2 * b6 + a3 * b5 + a4 * b4 + a5 * b3 + a6 * b2 + a7 * b1 + a8 * b0,
        a0 * b9 + a1 * b8 + a2 * b7 + a3 * b6 + a4 * b5 + a5 * b4 + a6 * b3 + a7 * b2 + a8 * b1 + a9 * b0,
        a1 * b9 + a2 * b8 + a3 * b7 + a4 * b6 + a5 * b5 + a6 * b4 + a7 * b3 + a8 * b2 + a9 * b1,
        a2 * b9 + a3 * b8 + a4 * b7 + a5 * b6 + a6 * b5 + a7 * b4 + a8 * b3 + a9 * b2,
        a3 * b9 + a4 * b8 + a5 * b7 + a6 * b6 + a7 * b5 + a8 * b4 + a9 * b3,
        a4 * b9 + a5 * b8 + a6 * b7 + a7 * b6 + a8 * b5 + a9 * b4,
        a5 * b9 + a6 * b8 + a7 * b7 + a8 * b6 + a9 * b5,
        a6 * b9 + a7 * b8 + a8 * b7 + a9 * b6,
        a7 * b9 + a8 * b8 + a9 * b7,
        a8 * b9 + a9 * b8,
        a9 * b9,
    )
}

/** Does the same as [columnsOfProduct] with a twice, and with 55 multiplications in place of 100. */
internal inline fun columnsOfSquare(
    a: IntArray,
    reduce: (
        c0: Long, c1: Long, c2: Long, c3: Long, c4: Long, c5: Long, c6: Long, c7: Long, c8: Long, c9: Long,
        c10: Long, c11: Long, c12: Long, c13: Long, c14: Long, c15: Long, c16: Long, c17: Long, c18: Long,
    ) -> Unit,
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

    reduce(
        a0 * a0,
        2 * (a0 * a1),
        2 * (a0 * a2) + a1 * a1,
        2 * (a0 * a3 + a1 * a2),
        2 * (a0 * a4 + a1 * a3) + a2 * a2,
        2 * (a0 * a5 + a1 * a4 + a2 * a3),
        2 * (a0 * a6 + a1 * a5 + a2 * a4) + a3 * a3,
        2 * (a0 * a7 + a1 * a6 + a2 * a5 + a3 * a4),
        2 * (a0 * a8 + a1 * a7 + a2 * a6 + a3 * a5) + a4 * a4,
        2 * (a0 * a9 + a1 * a8 + a2 * a7 + a3 * a6 + a4 * a5),
        2 * (a1 * a9 + a2 * a8 + a3 * a7 + a4 * a6) + a5 * a5,
        2 * (a2 * a9 + a3 * a8 + a4 * a7 + a5 * a6),
        2 * (a3 * a9 + a4 * a8 + a5 * a7) + a6 * a6,
        2 * (a4 * a9 + a5 * a8 + a6 * a7),
        2 * (a5 * a9 + a6 * a8) + a7 * a7,
        2 * (a6 * a9 + a7 * a8),
        2 * (a7 * a9) + a8 * a8,
        2 * (a8 * a9),
        a9 * a9,
    )
}
