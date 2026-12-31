@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeIntBE

private const val ROUNDS = 80

private val INITIAL_HALVES = halvesOf(INITIAL_STATE)
private val ROUND_CONSTANT_HALVES = halvesOf(ROUND_CONSTANTS)

/** The high half of word i at 2i, and its low half after it. */
private fun halvesOf(words: LongArray) = IntArray(2 * words.size) { index ->
    (words[index / 2] ushr (if (index % 2 == 0) 32 else 0)).toInt()
}

/** A word is two numbers: its high half and its low half. */
internal actual class Sha512State private constructor(
    /** The high half of word i at 2i, and its low half after it. */
    private val halves: IntArray,
) {
    actual constructor() : this(INITIAL_HALVES.copyOf())

    /**
     * The last 16 of the 80 words that [addBlock] derives from one block. The high half of word t is
     * at t mod 16, and its low half 16 places after it.
     */
    private val schedule = IntArray(32)

    actual fun addBlocks(bytes: ByteArray, offset: Int, count: Int) {
        for (block in 0 until count) addBlock(bytes, offset + SHA512_BLOCK_SIZE * block)
        // The last block can be computed from these words.
        schedule.fill(0)
    }

    /**
     * The names a to h, t1, sigma and sum are those of FIPS 180-4. An h after them stands for the
     * high half, and an l for the low half. A number after that counts the terms of a sum so far.
     *
     * Each half of a rotated word takes some bits from one half of the word and the others from the
     * other half. The two parts have no bit in common, so xor joins them.
     */
    private fun addBlock(bytes: ByteArray, offset: Int) {
        val k = ROUND_CONSTANT_HALVES
        val w = schedule
        for (t in 0 until 16) {
            w[t] = intBE(bytes, offset + 8 * t)
            w[16 + t] = intBE(bytes, offset + 8 * t + 4)
        }

        val state = halves
        var ah = state[0]
        var al = state[1]
        var bh = state[2]
        var bl = state[3]
        var ch = state[4]
        var cl = state[5]
        var dh = state[6]
        var dl = state[7]
        var eh = state[8]
        var el = state[9]
        var fh = state[10]
        var fl = state[11]
        var gh = state[12]
        var gl = state[13]
        var hh = state[14]
        var hl = state[15]
        for (t in 0 until ROUNDS) {
            val at = t and 15
            if (t >= 16) {
                // Word t replaces word t - 16, which no later round needs.
                val w15h = w[(t - 15) and 15]
                val w15l = w[16 + ((t - 15) and 15)]
                val w2h = w[(t - 2) and 15]
                val w2l = w[16 + ((t - 2) and 15)]
                val sigma0h = (w15h ushr 1) xor (w15l shl 31) xor (w15h ushr 8) xor (w15l shl 24) xor (w15h ushr 7)
                val sigma0l = (w15l ushr 1) xor (w15h shl 31) xor (w15l ushr 8) xor (w15h shl 24) xor
                    (w15l ushr 7) xor (w15h shl 25)
                val sigma1h = (w2h ushr 19) xor (w2l shl 13) xor (w2l ushr 29) xor (w2h shl 3) xor (w2h ushr 6)
                val sigma1l = (w2l ushr 19) xor (w2h shl 13) xor (w2h ushr 29) xor (w2l shl 3) xor
                    (w2l ushr 6) xor (w2h shl 26)
                val w16l = w[16 + at]
                val w7l = w[16 + ((t - 7) and 15)]
                val wl2 = w16l + w7l
                val wl3 = wl2 + sigma0l
                val wl4 = wl3 + sigma1l
                w[at] += w[(t - 7) and 15] + sigma0h + sigma1h +
                    carry(w16l, w7l, wl2) + carry(wl2, sigma0l, wl3) + carry(wl3, sigma1l, wl4)
                w[16 + at] = wl4
            }

            // t1 starts with the terms that the processor can add before it has the new e.
            val kl = k[2 * t + 1]
            val wl = w[16 + at]
            val t1l2 = hl + kl
            val t1l3 = t1l2 + wl
            val t1h3 = hh + k[2 * t] + w[at] + carry(hl, kl, t1l2) + carry(t1l2, wl, t1l3)
            val sum1h = (eh ushr 14) xor (el shl 18) xor (eh ushr 18) xor (el shl 14) xor (el ushr 9) xor (eh shl 23)
            val sum1l = (el ushr 14) xor (eh shl 18) xor (el ushr 18) xor (eh shl 14) xor (eh ushr 9) xor (el shl 23)
            // Ch of FIPS 180-4 with one operation less: the bits of f where e is 1, else of g.
            val choiceh = gh xor (eh and (fh xor gh))
            val choicel = gl xor (el and (fl xor gl))
            val t1l4 = t1l3 + choicel
            val t1l = t1l4 + sum1l
            val t1h = t1h3 + choiceh + sum1h + carry(t1l3, choicel, t1l4) + carry(t1l4, sum1l, t1l)

            val sum0h = (ah ushr 28) xor (al shl 4) xor (al ushr 2) xor (ah shl 30) xor (al ushr 7) xor (ah shl 25)
            val sum0l = (al ushr 28) xor (ah shl 4) xor (ah ushr 2) xor (al shl 30) xor (ah ushr 7) xor (al shl 25)
            // Maj of FIPS 180-4 with one operation less: each bit that two of a, b and c share.
            val majorityh = (ah and bh) xor (ch and (ah xor bh))
            val majorityl = (al and bl) xor (cl and (al xor bl))
            val al2 = t1l + sum0l
            val al3 = al2 + majorityl
            hh = gh
            hl = gl
            gh = fh
            gl = fl
            fh = eh
            fl = el
            el = dl + t1l
            eh = dh + t1h + carry(dl, t1l, el)
            dh = ch
            dl = cl
            ch = bh
            cl = bl
            bh = ah
            bl = al
            ah = t1h + sum0h + majorityh + carry(t1l, sum0l, al2) + carry(al2, majorityl, al3)
            al = al3
        }
        add(0, ah, al)
        add(1, bh, bl)
        add(2, ch, cl)
        add(3, dh, dl)
        add(4, eh, el)
        add(5, fh, fl)
        add(6, gh, gl)
        add(7, hh, hl)
    }

    /** Adds the word with the halves [high] and [low] to the word [index] of the state. */
    private fun add(index: Int, high: Int, low: Int) {
        val before = halves[2 * index + 1]
        val sum = before + low
        halves[2 * index] += high + carry(before, low, sum)
        halves[2 * index + 1] = sum
    }

    /**
     * 1 when [sum], the sum of [x] and [y] as numbers without a sign, lost a bit at the top, and
     * else 0. It has no branch, because the message can be a secret.
     */
    @Suppress("NOTHING_TO_INLINE")
    private inline fun carry(x: Int, y: Int, sum: Int): Int = ((x and y) or ((x or y) and sum.inv())) ushr 31

    /**
     * The four bytes from [offset] as a number, with the highest byte first. It is inline because
     * a call for each half of a word made the hash a few percent slower in Node.js.
     */
    @Suppress("NOTHING_TO_INLINE")
    private inline fun intBE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() shl 24) or
            ((bytes[offset + 1].toInt() and 0xff) shl 16) or
            ((bytes[offset + 2].toInt() and 0xff) shl 8) or
            (bytes[offset + 3].toInt() and 0xff)

    actual fun toBytes(): ByteArray {
        val bytes = ByteArray(4 * halves.size)
        for (index in halves.indices) bytes.writeIntBE(4 * index, halves[index])
        return bytes
    }

    actual fun copy(): Sha512State = Sha512State(halves.copyOf())

    actual fun clear() {
        halves.fill(0)
    }
}
