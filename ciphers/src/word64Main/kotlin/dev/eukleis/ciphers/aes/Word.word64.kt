@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readLongBE
import dev.eukleis.core.writeLongBE

internal actual typealias Word = Long

internal actual typealias Words = LongArray

internal actual const val wordSize: Int = 64

internal actual fun repeated(byte: Int): Long = byte * 0x0101010101010101

internal actual fun reverseBytes(word: Long): Long {
    val pairs = ((word and 0x00ff00ff00ff00ff) shl 8) or ((word ushr 8) and 0x00ff00ff00ff00ff)
    val halves = ((pairs and 0x0000ffff0000ffff) shl 16) or ((pairs ushr 16) and 0x0000ffff0000ffff)
    return halves.rotateLeft(32)
}

internal actual fun ByteArray.readWordBE(offset: Int): Long = readLongBE(offset)

internal actual fun ByteArray.writeWordBE(offset: Int, word: Long) {
    writeLongBE(offset, word)
}

internal actual const val blocksPerState: Int = 4

// Words 0 to 3 of the state get columns 0 and 2 of the four blocks, and words 4 to 7 columns 1 and 3.
// The bytes of the two columns alternate.
internal actual fun load(blocks: IntArray, state: LongArray) {
    for (block in 0 until 4) for (column in 0 until 2) {
        val at = 4 * block + column
        state[4 * column + block] = spread(blocks[at]) or (spread(blocks[at + 2]) shl 8)
    }
}

internal actual fun store(state: LongArray, blocks: IntArray) {
    for (block in 0 until 4) for (column in 0 until 2) {
        val at = 4 * block + column
        blocks[at] = gather(state[4 * column + block])
        blocks[at + 2] = gather(state[4 * column + block] ushr 8)
    }
}

/** The number whose bytes 0, 2, 4 and 6 are the four bytes of [word]. The others are 0. */
private fun spread(word: Int): Long {
    val halves = word.toLong() and 0xffffffff
    val pairs = (halves or (halves shl 16)) and 0x0000ffff0000ffff
    return (pairs or (pairs shl 8)) and 0x00ff00ff00ff00ff
}

/** Bytes 0, 2, 4 and 6 of [word] as one number. It undoes [spread]. */
private fun gather(word: Long): Int {
    val bytes = word and 0x00ff00ff00ff00ff
    val pairs = (bytes or (bytes ushr 8)) and 0x0000ffff0000ffff
    return (pairs or (pairs ushr 16)).toInt()
}

// A row has 16 bits, and a column in it has 4.
internal actual fun shiftRows(word: Long): Long {
    // Rows 2 and 3 by two columns: their halves change places.
    val halves = ((word ushr 8) xor word) and 0x00ff00ff00000000
    val shifted = word xor halves xor (halves shl 8)
    // Rows 1 and 3 by one column
    return (shifted and 0x0000ffff0000ffff) or
        ((shifted ushr 4) and 0x0fff00000fff0000) or
        ((shifted shl 12) and (0xf0000000f0000000u).toLong())
}
