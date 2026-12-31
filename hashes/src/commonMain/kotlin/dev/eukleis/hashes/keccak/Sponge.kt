package dev.eukleis.hashes.keccak

/**
 * The sponge construction of section 4 of FIPS 202: it takes in a message, and then gives out as
 * many bytes as the caller asks for.
 *
 * @param rate the number of bytes in a block, a multiple of 8
 * @param padding the first byte after the message. It keeps the functions apart that have the same
 * [rate].
 */
internal class Sponge(private val rate: Int, private val padding: Int) {
    private var state = KeccakState()

    /** The bytes of the message after its last whole block, and later the last block of the output. */
    private val block = ByteArray(rate)

    /** The number of bytes in [block] that belong to the message, and later the number that were given out. */
    private var position = 0

    private var messageEnded = false
    private var cleared = false

    /** Adds the bytes of [data] from [startIndex] up to [endIndex], without the one at [endIndex], to the message. */
    fun absorb(data: ByteArray, startIndex: Int, endIndex: Int) {
        checkNotCleared()
        check(!messageEnded) { "squeeze() has ended the message of this object" }
        // Before the first change to this object, so that a refused call leaves the message as it was.
        checkRange(data, startIndex, endIndex)
        var from = startIndex
        if (position > 0) {
            // Fill the block that an earlier call started.
            from += minOf(rate - position, endIndex - startIndex)
            data.copyInto(block, position, startIndex, from)
            position += from - startIndex
            if (position == rate) {
                absorbBlock(block, 0)
                position = 0
            }
        }
        // Whole blocks go to the state from data itself. Only the bytes after them are copied.
        while (endIndex - from >= rate) {
            absorbBlock(data, from)
            from += rate
        }
        data.copyInto(block, position, from, endIndex)
        position += endIndex - from
    }

    /** Writes the next bytes of the output to [output], from [startIndex] up to [endIndex]. The first call ends the message. */
    fun squeeze(output: ByteArray, startIndex: Int, endIndex: Int) {
        checkNotCleared()
        checkRange(output, startIndex, endIndex)
        if (!messageEnded) endMessage()
        var from = startIndex
        while (from < endIndex) {
            if (position == rate) {
                state.permute()
                if (endIndex - from >= rate) {
                    // A whole block goes to the output without a copy in block.
                    state.copyInto(output, from, rate)
                    from += rate
                    continue
                }
                state.copyInto(block, 0, rate)
                position = 0
            }
            val size = minOf(rate - position, endIndex - from)
            block.copyInto(output, from, position, position + size)
            position += size
            from += size
        }
    }

    /** A second sponge with the same message, and the same bytes given out so far. */
    fun copy(): Sponge {
        checkNotCleared()
        val copy = Sponge(rate, padding)
        copy.state = state.copy()
        block.copyInto(copy.block)
        copy.position = position
        copy.messageEnded = messageEnded
        return copy
    }

    /** Overwrites the message and the state with zeros. Every later call throws an exception. */
    fun clear() {
        cleared = true
        state.clear()
        block.fill(0)
    }

    private fun checkNotCleared() {
        check(!cleared) { "digest() has ended the message of this object" }
    }

    private fun absorbBlock(bytes: ByteArray, offset: Int) {
        state.xor(bytes, offset, rate)
        state.permute()
    }

    /** Adds the padding: the byte [padding], zeros, and the highest bit of the last byte of a block. */
    private fun endMessage() {
        block.fill(0, position)
        block[position] = padding.toByte()
        block[rate - 1] = (block[rate - 1].toInt() or 0x80).toByte()
        state.xor(block, 0, rate)
        messageEnded = true
        // Nothing is left of a block of output, so squeeze starts with a new one.
        position = rate
    }
}

/** Kotlin/JS does not check array indices, so a read or a write past the end would go unnoticed there. */
private fun checkRange(bytes: ByteArray, startIndex: Int, endIndex: Int) {
    if (startIndex < 0 || startIndex > endIndex || endIndex > bytes.size) {
        throw IndexOutOfBoundsException("no bytes from $startIndex to $endIndex in an array of ${bytes.size} bytes")
    }
}
