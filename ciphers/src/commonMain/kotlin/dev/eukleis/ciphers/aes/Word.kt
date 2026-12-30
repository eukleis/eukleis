package dev.eukleis.ciphers.aes

/**
 * The number that the code of AES and GHASH computes with: a `Long`, and on JS an `Int`.
 *
 * A `Long` holds twice as many bits, so the code needs half as many operations. JavaScript has no
 * fast numbers of 64 bits: with a `Long`, the same code took more than 20 times as long there.
 */
internal expect class Word {
    infix fun xor(other: Word): Word
    infix fun and(other: Word): Word
    infix fun or(other: Word): Word
    infix fun shl(bitCount: Int): Word
    infix fun ushr(bitCount: Int): Word
    fun inv(): Word
    operator fun times(other: Word): Word
}

/** An array of [size] words. */
internal expect class Words(size: Int) {
    val size: Int
    operator fun get(index: Int): Word
    operator fun set(index: Int, value: Word)
}

/** The number of bits in a [Word]. */
internal expect val wordSize: Int

/** The word whose bytes are all [byte], a number from 0 to 255. */
internal expect fun repeated(byte: Int): Word

/** The bytes of [word] in the opposite order. */
internal expect fun reverseBytes(word: Word): Word

/** Reads the bytes from [offset] as a word, with the first byte as the highest. */
internal expect fun ByteArray.readWordBE(offset: Int): Word

/** Writes [word] to the bytes from [offset], with the highest byte first. */
internal expect fun ByteArray.writeWordBE(offset: Int, word: Word)

/** Overwrites the words with zeros. */
internal fun Words.clear() {
    val zero = repeated(0)
    for (index in 0 until size) this[index] = zero
}

/**
 * The number of blocks that [Aes256] encrypts at once. Its state has 8 words, and a block has 128
 * bits, so this is [wordSize] / 16.
 */
internal expect val blocksPerState: Int

/**
 * Copies [blocks] into [state], which has 8 words. [blocks] has 4 numbers for each block, one for
 * each column, with the byte of row 0 as the lowest.
 *
 * After it, [transpose] gives a state in which word i holds bit i of all bytes. The bits of a row
 * are next to each other there, and those of row 0 are the lowest. In a row, the bits of a column
 * are next to each other, one for each block.
 */
internal expect fun load(blocks: IntArray, state: Words)

/** Copies [state] back into [blocks]. It undoes [load]. */
internal expect fun store(state: Words, blocks: IntArray)

/**
 * The step SHIFTROWS of AES for one [word] of the state: row r moves r columns to the left, and the
 * first r columns come back on the right.
 */
internal expect fun shiftRows(word: Word): Word
