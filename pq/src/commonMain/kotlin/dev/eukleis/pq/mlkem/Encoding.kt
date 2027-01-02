package dev.eukleis.pq.mlkem

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.maskOf

// The compression and the encoding of section 4.2.1 of FIPS 203.

/** round(2^[bits] / q · [x]) mod 2^[bits], for an [x] from 0 to q - 1 and at most 11 [bits]. */
// 315 / 2^20 is a little more than 1 / q. So the first line gives the quotient, or 1 more, and the
// remainder is negative in the second case. The largest product is 2^31 - 128.
@OptIn(InternalEukleisApi::class)
@Suppress("NOTHING_TO_INLINE")
internal inline fun compress(x: Int, bits: Int): Int {
    val dividend = (x shl bits) + Q / 2
    val quotient = (dividend * 315) ushr 20
    return (quotient + maskOf((dividend - quotient * Q) ushr 31)) and ((1 shl bits) - 1)
}

/** round(q / 2^[bits] · [y]), for a [y] of [bits] bits that is not a secret. */
@Suppress("NOTHING_TO_INLINE")
internal inline fun decompress(y: Int, bits: Int): Int = (y * Q + (1 shl (bits - 1))) shr bits

/** Writes 256 numbers of [bits] bits to the 32 · [bits] bytes from [start], with the lowest bit first. */
internal inline fun encode(bits: Int, bytes: ByteArray, start: Int, numberAt: (index: Int) -> Int) {
    var next = start
    var waiting = 0
    var waitingBits = 0
    for (index in 0 until N) {
        waiting = waiting or (numberAt(index) shl waitingBits)
        waitingBits += bits
        while (waitingBits >= 8) {
            bytes[next++] = waiting.toByte()
            waiting = waiting ushr 8
            waitingBits -= 8
        }
    }
}

/** Passes the 256 numbers of [bits] bits to [use] that [encode] has written from [start]. */
internal inline fun decode(bits: Int, bytes: ByteArray, start: Int, use: (index: Int, number: Int) -> Unit) {
    var next = start
    var waiting = 0
    var waitingBits = 0
    for (index in 0 until N) {
        while (waitingBits < bits) {
            waiting = waiting or ((bytes[next++].toInt() and 0xff) shl waitingBits)
            waitingBits += 8
        }
        use(index, waiting and ((1 shl bits) - 1))
        waiting = waiting ushr bits
        waitingBits -= bits
    }
}

/**
 * Writes the 256 numbers of 12 bits that [bytes] hold from [start] to [numbers], from [startOfNumbers].
 * Returns whether all of them are below q.
 */
internal fun decodeCanonical(bytes: ByteArray, start: Int, numbers: ShortArray, startOfNumbers: Int): Boolean {
    var allBelowQ = -1
    decode(12, bytes, start) { index, number ->
        // The difference is negative for a number below q.
        allBelowQ = allBelowQ and (number - Q)
        numbers[startOfNumbers + index] = number.toShort()
    }
    return allBelowQ < 0
}
