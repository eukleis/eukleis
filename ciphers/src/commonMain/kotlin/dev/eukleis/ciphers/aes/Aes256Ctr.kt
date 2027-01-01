@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntBE
import dev.eukleis.core.readIntLE

/**
 * The key stream of AES-256 in counter mode, as GCM uses it: it encrypts [firstBlock] and the blocks
 * after it. The last four bytes of a block are a number, which goes up by 1 from block to block, and
 * goes on at 0 after 2^32 - 1. The other bytes stay the same.
 *
 * An object is for one message.
 *
 * @param firstBlock 16 bytes. The object does not keep the array.
 */
internal class Aes256Ctr(private val aes: Aes256, firstBlock: ByteArray) {
    /** The next block: three columns as [Aes256] takes them, and then the number. */
    private val nextBlock = IntArray(4) { if (it < 3) firstBlock.readIntLE(4 * it) else firstBlock.readIntBE(12) }

    /** The blocks of the key stream that [xor] takes its numbers from. */
    private val blocks = IntArray(4 * blocksPerState)

    /** How many numbers of [blocks] are used up. */
    private var used = blocks.size

    private val state = Words(8)

    /**
     * Adds the next bytes of the key stream to the bytes of [data] before [endIndex]. It uses up
     * whole numbers of 4 bytes, so only the last call for a message can have another size.
     */
    fun xor(data: ByteArray, endIndex: Int = data.size) {
        var at = 0
        while (at < endIndex) {
            if (used == blocks.size) nextBlocks()
            val word = blocks[used++]
            if (endIndex - at >= 4) {
                // In place, because readIntLE and writeIntLE took a third of the time on macOS.
                data[at] = (data[at].toInt() xor word).toByte()
                data[at + 1] = (data[at + 1].toInt() xor (word ushr 8)).toByte()
                data[at + 2] = (data[at + 2].toInt() xor (word ushr 16)).toByte()
                data[at + 3] = (data[at + 3].toInt() xor (word ushr 24)).toByte()
            } else {
                for (index in at until endIndex) {
                    data[index] = (data[index].toInt() xor (word ushr (8 * (index - at)))).toByte()
                }
            }
            at += 4
        }
    }

    private fun nextBlocks() {
        for (block in 0 until blocksPerState) {
            for (column in 0 until 3) blocks[4 * block + column] = nextBlock[column]
            // The highest byte of the number comes first.
            blocks[4 * block + 3] = reverseBytesOfInt(nextBlock[3]++)
        }
        aes.encrypt(blocks, state)
        used = 0
    }

    /** Overwrites the key stream and the next block with zeros. */
    fun clear() {
        nextBlock.fill(0)
        blocks.fill(0)
        state.clear()
    }
}

private fun reverseBytesOfInt(number: Int): Int =
    (((number and 0x00ff00ff) shl 8) or ((number ushr 8) and 0x00ff00ff)).rotateLeft(16)
