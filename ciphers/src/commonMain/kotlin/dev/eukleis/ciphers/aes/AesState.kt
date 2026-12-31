package dev.eukleis.ciphers.aes

// The state of Aes256 is an array of 8 words. Where a byte of a block is in it depends on the size of
// a Word.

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
