package dev.eukleis.pq.mlkem

// The transform of section 4.3 of FIPS 203, and the multiplication of polynomials with it.
//
// The comments give the largest size that a number can have at each step. Nothing is reduced in
// between, because an Int has room: each product stays below LARGEST_PRODUCT.
//
// The loops with a step are while loops, and each function reads a property once into a local
// variable. With `until … step`, and with a read in each pass, the inner product took several times as
// long on native targets, Wasm and JS.

/** The number of coefficients of a polynomial. */
internal const val N = 256

/** 2^32 / 128 mod q. It removes the factor 128 that the steps of [inverseNtt] add. */
private const val FACTOR_OF_INVERSE = 1441

/**
 * 17^(the 7 bits of i in the other order) · 2^16 mod q, from -1664 to 1664: the numbers of appendix A
 * of FIPS 203, for [montgomeryReduce].
 */
private val zetas = IntArray(128) { index ->
    var power = 65536 % Q
    for (bit in 0 until 7) {
        // 17^64, 17^32, ... for the bits from the lowest one on
        if ((index shr bit) and 1 == 1) repeat(64 shr bit) { power = power * 17 % Q }
    }
    if (power > Q / 2) power - Q else power
}

/**
 * Replaces each polynomial in [numbers], which has 256 numbers for each, with its transform.
 *
 * The numbers have a size of at most q before and of at most 17,000 after.
 */
// Each of the 7 rounds adds at most 1664/2^16 of the size and 1665, which makes 16,600 at the end.
//
// The function is inline because of Wasm. In some programs, V8 inlined it into NttVector.transform, and
// then reached its limit for inlining there. So the index checks of Kotlin stayed calls in the innermost
// loop, and the transform took several times as long. The limit depends on the size of the caller before
// V8 inlines anything, and with `inline` this loop is part of that size.
@Suppress("NOTHING_TO_INLINE")
internal inline fun ntt(numbers: IntArray) {
    val factors = zetas
    var start = 0
    while (start < numbers.size) {
        val end = start + N
        var next = 1
        var length = 128
        while (length >= 2) {
            var block = start
            while (block < end) {
                val zeta = factors[next++]
                for (index in block until block + length) {
                    val first = numbers[index]
                    val product = montgomeryReduce(zeta * numbers[index + length])
                    numbers[index] = first + product
                    numbers[index + length] = first - product
                }
                block += 2 * length
            }
            length = length shr 1
        }
        start = end
    }
}

/**
 * Replaces a transform with its polynomial, times 2^16 to undo the division of [innerProduct].
 *
 * The [numbers] are those that [innerProduct] gives. They have a size of at most 26,000 after.
 */
// Each round doubles the size at most. So 8,500 becomes 1,088,000 at the end, and the products of the
// last round and of the last line are at most 1664 and 1441 times that.
internal fun inverseNtt(numbers: IntArray) {
    val factors = zetas
    var next = 127
    var length = 2
    while (length <= 128) {
        var block = 0
        while (block < N) {
            val zeta = factors[next--]
            for (index in block until block + length) {
                val first = numbers[index]
                val second = numbers[index + length]
                numbers[index] = first + second
                numbers[index + length] = montgomeryReduce(zeta * (second - first))
            }
            block += 2 * length
        }
        length = length shl 1
    }
    for (index in 0 until N) numbers[index] = montgomeryReduce(FACTOR_OF_INVERSE * numbers[index])
}

/** [count] polynomials that [innerProduct] multiplies with others. */
internal class NttVector(val count: Int) {
    /** The polynomials, one after the other. After [transform], their transforms. */
    val numbers = IntArray(N * count)

    /** Each second number of a pair in [numbers], times γ of section 4.3.1. */
    val timesGamma = IntArray(N / 2 * count)

    /** Transforms the polynomials, whose numbers have a size of at most q. */
    fun transform() {
        val factors = zetas
        ntt(numbers)
        for (index in 0 until count) {
            val start = N * index
            for (pair in 0 until N / 2) {
                // γ is zeta for a pair with an even index, and -zeta for the next one.
                val product = montgomeryReduce(factors[64 + pair / 2] * numbers[start + 2 * pair + 1])
                timesGamma[start / 2 + pair] = if (pair % 2 == 0) product else -product
            }
        }
    }

    fun clear() {
        numbers.fill(0)
        timesGamma.fill(0)
    }
}

/**
 * Sets [result] to the sum of the products of each polynomial of [second] with one of [first],
 * divided by 2^16. All are transforms. The numbers of [first] are from 0 to q - 1.
 *
 * The polynomial of [first] for the first one of [second] starts at [start], and each further one
 * [step] numbers later. So [first] can be a matrix, and [step] chooses a row or a column.
 *
 * The result has a size of at most 8,500.
 */
// With four polynomials, each sum has eight products of at most 3328 · 16,600, so it is below 4.5 · 10^8.
internal fun innerProduct(first: ShortArray, start: Int, step: Int, second: NttVector, result: IntArray) {
    val numbers = second.numbers
    val timesGamma = second.timesGamma
    for (pair in 0 until N / 2) {
        var sum0 = 0
        var sum1 = 0
        var indexInFirst = start + 2 * pair
        var pairInSecond = pair
        while (pairInSecond < timesGamma.size) {
            val a0 = first[indexInFirst].toInt()
            val a1 = first[indexInFirst + 1].toInt()
            val b0 = numbers[2 * pairInSecond]
            val b1 = numbers[2 * pairInSecond + 1]
            // (a0 + a1·X) · (b0 + b1·X), where X² is γ
            sum0 += a0 * b0 + a1 * timesGamma[pairInSecond]
            sum1 += a0 * b1 + a1 * b0
            indexInFirst += step
            pairInSecond += N / 2
        }
        result[2 * pair] = montgomeryReduce(sum0)
        result[2 * pair + 1] = montgomeryReduce(sum1)
    }
}
