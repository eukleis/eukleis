package dev.eukleis.hashes.keccak

// These functions have a file of their own, without a top-level property that needs code to set
// it. In a file with one, Kotlin/JS starts each function with a check whether that code has run,
// and that slows such short functions down a lot.

/** Moves the 16 even bits of [word] to its lower half and the odd bits to its upper half. */
internal fun separateBits(word: Int): Int {
    var bits = swapBits(word, 1, 0x22222222)
    bits = swapBits(bits, 2, 0x0c0c0c0c)
    bits = swapBits(bits, 4, 0x00f000f0)
    return swapBits(bits, 8, 0x0000ff00)
}

/** The opposite of [separateBits]. */
internal fun mixBits(word: Int): Int {
    var bits = swapBits(word, 8, 0x0000ff00)
    bits = swapBits(bits, 4, 0x00f000f0)
    bits = swapBits(bits, 2, 0x0c0c0c0c)
    return swapBits(bits, 1, 0x22222222)
}

/** The even bits of a lane. [low] and [high] are its two halves after [separateBits]. */
internal fun evenBits(low: Int, high: Int): Int = (low and 0xffff) or (high shl 16)

/** The odd bits of a lane. [low] and [high] are its two halves after [separateBits]. */
internal fun oddBits(low: Int, high: Int): Int = (low ushr 16) or (high and 0xffff0000.toInt())

/** Swaps the bits of [word] that [mask] has with those that are [distance] places above them. */
private fun swapBits(word: Int, distance: Int, mask: Int): Int {
    val differences = (word xor (word ushr distance)) and mask
    return word xor differences xor (differences shl distance)
}
