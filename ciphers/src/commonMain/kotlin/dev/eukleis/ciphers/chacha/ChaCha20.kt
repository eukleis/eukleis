@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.chacha

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntLE
import dev.eukleis.core.writeIntLE

/** The number of bytes in one block of the key stream. */
internal const val BLOCK_SIZE: Int = 64

/** The index of the word of the state that counts the blocks. */
private const val COUNTER = 12

/**
 * The key stream of ChaCha20, which section 2.4 of RFC 8439 defines, from block [counter] on.
 *
 * @param key 32 bytes
 * @param nonce 12 bytes
 */
internal class ChaCha20(key: ByteArray, nonce: ByteArray, counter: Int = 0) {
    /** The state of section 2.3 of RFC 8439, for the next block. [clear] overwrites it. */
    internal val state: IntArray = initialState(key)

    /** The words of the current block of the key stream. */
    private val block = IntArray(16)

    init {
        state[COUNTER] = counter
        for (index in 0 until 3) state[COUNTER + 1 + index] = nonce.readIntLE(4 * index)
    }

    /**
     * Encrypts or decrypts [data] in place, up to the byte before [endIndex].
     *
     * Each call starts at a new block of the key stream, also when the call before it left a part
     * of its last block unused. The counter does not pass 2^32 - 1: that takes 256 GiB, and an
     * array holds less than 2 GiB.
     */
    fun xor(data: ByteArray, endIndex: Int = data.size) {
        var position = if (processesBlockPairs) endIndex - endIndex % (2 * BLOCK_SIZE) else 0
        if (position > 0) xorPairs(data, position)
        while (position < endIndex) {
            permute(state, block)
            for (index in block.indices) block[index] += state[index]
            state[COUNTER]++

            val size = minOf(BLOCK_SIZE, endIndex - position)
            if (size == BLOCK_SIZE) {
                for (index in block.indices) {
                    val word = block[index]
                    val at = position + 4 * index
                    data[at] = (data[at].toInt() xor word).toByte()
                    data[at + 1] = (data[at + 1].toInt() xor (word ushr 8)).toByte()
                    data[at + 2] = (data[at + 2].toInt() xor (word ushr 16)).toByte()
                    data[at + 3] = (data[at + 3].toInt() xor (word ushr 24)).toByte()
                }
            } else {
                for (index in 0 until size) {
                    val at = position + index
                    data[at] = (data[at].toInt() xor (block[index / 4] ushr (8 * (index % 4)))).toByte()
                }
            }
            position += size
        }
    }

    /** Does what [xor] does, two blocks at a time. [endIndex] is a multiple of 128. */
    private fun xorPairs(data: ByteArray, endIndex: Int) {
        val blocks = IntArray(32)
        var position = 0
        while (position < endIndex) {
            writeTwoBlocks(state, blocks)
            state[COUNTER] += 2
            for (index in 0 until 32) {
                val word = blocks[index]
                val at = position + 4 * index
                data[at] = (data[at].toInt() xor word).toByte()
                data[at + 1] = (data[at + 1].toInt() xor (word ushr 8)).toByte()
                data[at + 2] = (data[at + 2].toInt() xor (word ushr 16)).toByte()
                data[at + 3] = (data[at + 3].toInt() xor (word ushr 24)).toByte()
            }
            position += 2 * BLOCK_SIZE
        }
        blocks.fill(0)
    }

    /** Overwrites the key, the nonce and the last block of the key stream with zeros. */
    fun clear() {
        state.fill(0)
        block.fill(0)
    }
}

/**
 * The key stream of XChaCha20, which section 2.3 of draft-irtf-cfrg-xchacha-03 defines, from block
 * [counter] on. It is the one of ChaCha20 for a new key, which comes from [key] and most of [nonce].
 *
 * @param key 32 bytes
 * @param nonce 24 bytes
 */
internal fun xChaCha20(key: ByteArray, nonce: ByteArray, counter: Int = 0): ChaCha20 {
    val subkey = hChaCha20(key, nonce)
    // The last 8 bytes of the nonce, after 4 zeros
    val rest = ByteArray(12)
    nonce.copyInto(rest, destinationOffset = 4, startIndex = 16, endIndex = 24)
    val stream = ChaCha20(subkey, rest, counter)
    subkey.fill(0)
    return stream
}

/**
 * The 32 bytes that HChaCha20 derives from [key] and the first 16 bytes of [nonce]. Section 2.2 of
 * draft-irtf-cfrg-xchacha-03 defines it.
 */
internal fun hChaCha20(key: ByteArray, nonce: ByteArray): ByteArray {
    val state = initialState(key)
    for (index in 0 until 4) state[COUNTER + index] = nonce.readIntLE(4 * index)
    // Without the addition of the first state, which gives a block of the key stream.
    permute(state, state)
    val subkey = ByteArray(32)
    for (index in 0 until 4) {
        subkey.writeIntLE(4 * index, state[index])
        subkey.writeIntLE(16 + 4 * index, state[12 + index])
    }
    state.fill(0)
    return subkey
}

/** The state of section 2.3 of RFC 8439 with the constants and the [key], and without its last four words. */
private fun initialState(key: ByteArray): IntArray {
    val state = IntArray(16)
    // "expand 32-byte k" in ASCII
    state[0] = 0x61707865
    state[1] = 0x3320646e
    state[2] = 0x79622d32
    state[3] = 0x6b206574
    for (index in 0 until 8) state[4 + index] = key.readIntLE(4 * index)
    return state
}

/** Writes [state] after the 20 rounds of section 2.3 of RFC 8439 to [result]. */
private fun permute(state: IntArray, result: IntArray) {
    var x0 = state[0]
    var x1 = state[1]
    var x2 = state[2]
    var x3 = state[3]
    var x4 = state[4]
    var x5 = state[5]
    var x6 = state[6]
    var x7 = state[7]
    var x8 = state[8]
    var x9 = state[9]
    var x10 = state[10]
    var x11 = state[11]
    var x12 = state[12]
    var x13 = state[13]
    var x14 = state[14]
    var x15 = state[15]
    repeat(10) {
        // The four columns
        quarterRound(x0, x4, x8, x12) { a, b, c, d -> x0 = a; x4 = b; x8 = c; x12 = d }
        quarterRound(x1, x5, x9, x13) { a, b, c, d -> x1 = a; x5 = b; x9 = c; x13 = d }
        quarterRound(x2, x6, x10, x14) { a, b, c, d -> x2 = a; x6 = b; x10 = c; x14 = d }
        quarterRound(x3, x7, x11, x15) { a, b, c, d -> x3 = a; x7 = b; x11 = c; x15 = d }
        // The four diagonals
        quarterRound(x0, x5, x10, x15) { a, b, c, d -> x0 = a; x5 = b; x10 = c; x15 = d }
        quarterRound(x1, x6, x11, x12) { a, b, c, d -> x1 = a; x6 = b; x11 = c; x12 = d }
        quarterRound(x2, x7, x8, x13) { a, b, c, d -> x2 = a; x7 = b; x8 = c; x13 = d }
        quarterRound(x3, x4, x9, x14) { a, b, c, d -> x3 = a; x4 = b; x9 = c; x14 = d }
    }
    result[0] = x0
    result[1] = x1
    result[2] = x2
    result[3] = x3
    result[4] = x4
    result[5] = x5
    result[6] = x6
    result[7] = x7
    result[8] = x8
    result[9] = x9
    result[10] = x10
    result[11] = x11
    result[12] = x12
    result[13] = x13
    result[14] = x14
    result[15] = x15
}

/**
 * Writes two blocks of the key stream to [result]: the one of [state], and the one after it.
 *
 * Most steps in a block need the result of the step before them, so a processor has time left to
 * compute a second block next to the first one.
 */
private fun writeTwoBlocks(state: IntArray, result: IntArray) {
    var x0 = state[0]
    var x1 = state[1]
    var x2 = state[2]
    var x3 = state[3]
    var x4 = state[4]
    var x5 = state[5]
    var x6 = state[6]
    var x7 = state[7]
    var x8 = state[8]
    var x9 = state[9]
    var x10 = state[10]
    var x11 = state[11]
    var x12 = state[COUNTER]
    var x13 = state[13]
    var x14 = state[14]
    var x15 = state[15]
    var y0 = x0
    var y1 = x1
    var y2 = x2
    var y3 = x3
    var y4 = x4
    var y5 = x5
    var y6 = x6
    var y7 = x7
    var y8 = x8
    var y9 = x9
    var y10 = x10
    var y11 = x11
    var y12 = x12 + 1
    var y13 = x13
    var y14 = x14
    var y15 = x15
    repeat(10) {
        // The four columns
        quarterRound(x0, x4, x8, x12) { a, b, c, d -> x0 = a; x4 = b; x8 = c; x12 = d }
        quarterRound(y0, y4, y8, y12) { a, b, c, d -> y0 = a; y4 = b; y8 = c; y12 = d }
        quarterRound(x1, x5, x9, x13) { a, b, c, d -> x1 = a; x5 = b; x9 = c; x13 = d }
        quarterRound(y1, y5, y9, y13) { a, b, c, d -> y1 = a; y5 = b; y9 = c; y13 = d }
        quarterRound(x2, x6, x10, x14) { a, b, c, d -> x2 = a; x6 = b; x10 = c; x14 = d }
        quarterRound(y2, y6, y10, y14) { a, b, c, d -> y2 = a; y6 = b; y10 = c; y14 = d }
        quarterRound(x3, x7, x11, x15) { a, b, c, d -> x3 = a; x7 = b; x11 = c; x15 = d }
        quarterRound(y3, y7, y11, y15) { a, b, c, d -> y3 = a; y7 = b; y11 = c; y15 = d }
        // The four diagonals
        quarterRound(x0, x5, x10, x15) { a, b, c, d -> x0 = a; x5 = b; x10 = c; x15 = d }
        quarterRound(y0, y5, y10, y15) { a, b, c, d -> y0 = a; y5 = b; y10 = c; y15 = d }
        quarterRound(x1, x6, x11, x12) { a, b, c, d -> x1 = a; x6 = b; x11 = c; x12 = d }
        quarterRound(y1, y6, y11, y12) { a, b, c, d -> y1 = a; y6 = b; y11 = c; y12 = d }
        quarterRound(x2, x7, x8, x13) { a, b, c, d -> x2 = a; x7 = b; x8 = c; x13 = d }
        quarterRound(y2, y7, y8, y13) { a, b, c, d -> y2 = a; y7 = b; y8 = c; y13 = d }
        quarterRound(x3, x4, x9, x14) { a, b, c, d -> x3 = a; x4 = b; x9 = c; x14 = d }
        quarterRound(y3, y4, y9, y14) { a, b, c, d -> y3 = a; y4 = b; y9 = c; y14 = d }
    }
    result[0] = x0 + state[0]
    result[1] = x1 + state[1]
    result[2] = x2 + state[2]
    result[3] = x3 + state[3]
    result[4] = x4 + state[4]
    result[5] = x5 + state[5]
    result[6] = x6 + state[6]
    result[7] = x7 + state[7]
    result[8] = x8 + state[8]
    result[9] = x9 + state[9]
    result[10] = x10 + state[10]
    result[11] = x11 + state[11]
    result[12] = x12 + state[COUNTER]
    result[13] = x13 + state[13]
    result[14] = x14 + state[14]
    result[15] = x15 + state[15]
    result[16] = y0 + state[0]
    result[17] = y1 + state[1]
    result[18] = y2 + state[2]
    result[19] = y3 + state[3]
    result[20] = y4 + state[4]
    result[21] = y5 + state[5]
    result[22] = y6 + state[6]
    result[23] = y7 + state[7]
    result[24] = y8 + state[8]
    result[25] = y9 + state[9]
    result[26] = y10 + state[10]
    result[27] = y11 + state[11]
    result[28] = y12 + state[COUNTER] + 1
    result[29] = y13 + state[13]
    result[30] = y14 + state[14]
    result[31] = y15 + state[15]
}

/** The quarter round of section 2.1 of RFC 8439. A function returns one value, so [set] takes the four results. */
private inline fun quarterRound(a: Int, b: Int, c: Int, d: Int, set: (a: Int, b: Int, c: Int, d: Int) -> Unit) {
    val a1 = a + b
    val d1 = (d xor a1).rotateLeft(16)
    val c1 = c + d1
    val b1 = (b xor c1).rotateLeft(12)
    val a2 = a1 + b1
    val d2 = (d1 xor a2).rotateLeft(8)
    val c2 = c1 + d2
    val b2 = (b1 xor c2).rotateLeft(7)
    set(a2, b2, c2, d2)
}
