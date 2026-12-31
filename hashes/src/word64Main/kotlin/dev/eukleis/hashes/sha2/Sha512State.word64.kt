@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeLongBE

internal actual class Sha512State private constructor(
    private val words: LongArray,
) {
    actual constructor() : this(INITIAL_STATE.copyOf())

    /** The last 16 of the 80 words that [addBlock] derives from one block. No round needs more. */
    private val schedule = LongArray(16)

    actual fun addBlocks(bytes: ByteArray, offset: Int, count: Int) {
        for (block in 0 until count) addBlock(bytes, offset + SHA512_BLOCK_SIZE * block)
        // The last block can be computed from these words.
        schedule.fill(0)
    }

    /** The names a to h, t1, sigma and sum are those of FIPS 180-4. */
    private fun addBlock(bytes: ByteArray, offset: Int) {
        val k = ROUND_CONSTANTS
        val w = schedule
        for (t in w.indices) w[t] = longBE(bytes, offset + 8 * t)

        val state = words
        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        var e = state[4]
        var f = state[5]
        var g = state[6]
        var h = state[7]
        for (t in k.indices) {
            if (t >= 16) {
                // Word t replaces word t - 16, which no later round needs.
                val w15 = w[(t - 15) and 15]
                val w2 = w[(t - 2) and 15]
                val sigma0 = w15.rotateRight(1) xor w15.rotateRight(8) xor (w15 ushr 7)
                val sigma1 = w2.rotateRight(19) xor w2.rotateRight(61) xor (w2 ushr 6)
                w[t and 15] += sigma0 + w[(t - 7) and 15] + sigma1
            }
            val sum1 = e.rotateRight(14) xor e.rotateRight(18) xor e.rotateRight(41)
            // Ch of FIPS 180-4 with one operation less: the bits of f where e is 1, else of g.
            val choice = g xor (e and (f xor g))
            val t1 = h + sum1 + choice + k[t] + w[t and 15]
            val sum0 = a.rotateRight(28) xor a.rotateRight(34) xor a.rotateRight(39)
            // Maj of FIPS 180-4 with one operation less: each bit that two of a, b and c share.
            val majority = (a and b) xor (c and (a xor b))
            h = g
            g = f
            f = e
            e = d + t1
            d = c
            c = b
            b = a
            a = t1 + sum0 + majority
        }
        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
        state[4] += e
        state[5] += f
        state[6] += g
        state[7] += h
    }

    actual fun toBytes(): ByteArray {
        val bytes = ByteArray(8 * words.size)
        for (index in words.indices) bytes.writeLongBE(8 * index, words[index])
        return bytes
    }

    actual fun copy(): Sha512State = Sha512State(words.copyOf())

    actual fun clear() {
        words.fill(0)
    }
}

/**
 * The eight bytes from [offset] as a number, with the highest byte first. `readLongBE` of `core`
 * does the same, but it checks its range for each word, and that is slower on native.
 */
private fun longBE(bytes: ByteArray, offset: Int): Long =
    (bytes[offset].toLong() shl 56) or
        ((bytes[offset + 1].toLong() and 0xff) shl 48) or
        ((bytes[offset + 2].toLong() and 0xff) shl 40) or
        ((bytes[offset + 3].toLong() and 0xff) shl 32) or
        ((bytes[offset + 4].toLong() and 0xff) shl 24) or
        ((bytes[offset + 5].toLong() and 0xff) shl 16) or
        ((bytes[offset + 6].toLong() and 0xff) shl 8) or
        (bytes[offset + 7].toLong() and 0xff)
