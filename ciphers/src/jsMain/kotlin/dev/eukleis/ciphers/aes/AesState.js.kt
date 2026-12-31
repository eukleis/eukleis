package dev.eukleis.ciphers.aes

internal actual const val blocksPerState: Int = 2

// Word i of the state gets column i / 2 of block i % 2.
internal actual fun load(blocks: IntArray, state: IntArray) {
    for (index in 0 until 8) state[index] = blocks[4 * (index % 2) + index / 2]
}

internal actual fun store(state: IntArray, blocks: IntArray) {
    for (index in 0 until 8) blocks[4 * (index % 2) + index / 2] = state[index]
}

// A row has 8 bits, and a column in it has 2.
internal actual fun shiftRows(word: Int): Int {
    // Rows 2 and 3 by two columns: their halves change places.
    val halves = ((word ushr 4) xor word) and 0x0f0f0000
    val shifted = word xor halves xor (halves shl 4)
    // Rows 1 and 3 by one column
    return (shifted and 0x00ff00ff) or ((shifted ushr 2) and 0x3f003f00) or ((shifted shl 6) and 0xc000c000.toInt())
}
