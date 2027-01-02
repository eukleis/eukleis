package dev.eukleis.pq.mlkem

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf

// The numbers of ML-KEM are remainders mod q, in an Int. No function here divides by q with / or %.
// On many processors, the time of a division depends on the number.

/** The prime q of FIPS 203. */
internal const val Q = 3329

/** The inverse of [Q] mod 2^16. */
private const val INVERSE_OF_Q = -3327

/** The largest number that [montgomeryReduce] takes, 2^31 - 1 - 2^15·q. A larger one can overflow an Int. */
internal const val LARGEST_PRODUCT = 2_038_398_975

/** The largest number that [canonical] takes. */
internal const val LARGEST_TO_REDUCE = 100_000

/**
 * A number r with r · 2^16 = [x] mod q, for an [x] from -[LARGEST_PRODUCT] to [LARGEST_PRODUCT].
 *
 * The size of r is at most that of [x] divided by 2^16, plus 1665.
 */
// x - m·q is a multiple of 2^16, because m = x · q^-1 mod 2^16.
@Suppress("NOTHING_TO_INLINE")
internal inline fun montgomeryReduce(x: Int): Int = (x - (x * INVERSE_OF_Q).toShort() * Q) shr 16

/** The remainder of [x] from 0 to q - 1, for an [x] from -[LARGEST_TO_REDUCE] to [LARGEST_TO_REDUCE]. */
@OptIn(InternalEukleisApi::class)
@Suppress("NOTHING_TO_INLINE")
internal inline fun canonical(x: Int): Int {
    // 20159 / 2^26 is about 1 / q. So this is x / q, rounded, and the remainder can be negative.
    val remainder = x - ((x * 20159 + (1 shl 25)) shr 26) * Q
    return remainder + (maskOf(remainder ushr 31) and Q)
}
