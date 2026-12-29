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
    private val state = initialState(key)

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
        var position = 0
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
    // Each group of four lines is one quarter round. A Kotlin function returns one value and not
    // four, so the quarter rounds are written out.
    repeat(10) {
        // The four columns
        x0 += x4; x12 = (x12 xor x0).rotateLeft(16)
        x8 += x12; x4 = (x4 xor x8).rotateLeft(12)
        x0 += x4; x12 = (x12 xor x0).rotateLeft(8)
        x8 += x12; x4 = (x4 xor x8).rotateLeft(7)

        x1 += x5; x13 = (x13 xor x1).rotateLeft(16)
        x9 += x13; x5 = (x5 xor x9).rotateLeft(12)
        x1 += x5; x13 = (x13 xor x1).rotateLeft(8)
        x9 += x13; x5 = (x5 xor x9).rotateLeft(7)

        x2 += x6; x14 = (x14 xor x2).rotateLeft(16)
        x10 += x14; x6 = (x6 xor x10).rotateLeft(12)
        x2 += x6; x14 = (x14 xor x2).rotateLeft(8)
        x10 += x14; x6 = (x6 xor x10).rotateLeft(7)

        x3 += x7; x15 = (x15 xor x3).rotateLeft(16)
        x11 += x15; x7 = (x7 xor x11).rotateLeft(12)
        x3 += x7; x15 = (x15 xor x3).rotateLeft(8)
        x11 += x15; x7 = (x7 xor x11).rotateLeft(7)

        // The four diagonals
        x0 += x5; x15 = (x15 xor x0).rotateLeft(16)
        x10 += x15; x5 = (x5 xor x10).rotateLeft(12)
        x0 += x5; x15 = (x15 xor x0).rotateLeft(8)
        x10 += x15; x5 = (x5 xor x10).rotateLeft(7)

        x1 += x6; x12 = (x12 xor x1).rotateLeft(16)
        x11 += x12; x6 = (x6 xor x11).rotateLeft(12)
        x1 += x6; x12 = (x12 xor x1).rotateLeft(8)
        x11 += x12; x6 = (x6 xor x11).rotateLeft(7)

        x2 += x7; x13 = (x13 xor x2).rotateLeft(16)
        x8 += x13; x7 = (x7 xor x8).rotateLeft(12)
        x2 += x7; x13 = (x13 xor x2).rotateLeft(8)
        x8 += x13; x7 = (x7 xor x8).rotateLeft(7)

        x3 += x4; x14 = (x14 xor x3).rotateLeft(16)
        x9 += x14; x4 = (x4 xor x9).rotateLeft(12)
        x3 += x4; x14 = (x14 xor x3).rotateLeft(8)
        x9 += x14; x4 = (x4 xor x9).rotateLeft(7)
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
