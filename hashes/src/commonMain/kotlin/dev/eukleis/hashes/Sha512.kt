// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass
@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeLongBE
import dev.eukleis.hashes.sha2.SHA512_BLOCK_SIZE
import dev.eukleis.hashes.sha2.Sha512State
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads

/** The SHA-512 digest of [data], which has 64 bytes. */
public fun sha512(data: ByteArray): ByteArray = Sha512().update(data).digest()

/**
 * Computes the SHA-512 digest of a message that arrives in parts.
 *
 * ```
 * val digest = Sha512().update(header).update(body).digest()
 * ```
 *
 * The result is the digest that [sha512] gives for the parts joined into one array.
 *
 * One object hashes one message. After [digest], a call of [update], [digest] or [copy] throws an
 * [IllegalStateException]. Two threads must not use one object at the same time.
 *
 * [digest] overwrites the bytes of the message that the object holds, and the state that it
 * derived from them, with zeros. The runtime can have left copies of both in memory. An object
 * that never gets to [digest] keeps both.
 */
public class Sha512 private constructor(private val state: Sha512State) {
    public constructor() : this(Sha512State())

    /** The bytes after the last whole block, of which there are [buffered]. */
    private val buffer = ByteArray(SHA512_BLOCK_SIZE)
    private var buffered = 0

    /** The number of bytes in the message so far. An `Int` would overflow at 2 GiB. */
    private var length = 0L

    private var finished = false

    // Each function below carries @Throws for the exceptions that the KDoc names. Without the
    // annotation, such an exception ends a Swift program that calls the function.

    /**
     * Adds all of [data] to the message.
     *
     * Returns this object, so that one expression can hold several calls.
     */
    // Not a default of startIndex below: Swift gets no default arguments, and a caller there would
    // have to pass both indices.
    @Throws(IllegalStateException::class)
    public fun update(data: ByteArray): Sha512 = update(data, 0, data.size)

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without [endIndex], it adds all bytes from [startIndex]. [endIndex]
     * is an index. The last argument of `MessageDigest.update` in Java is a number of bytes.
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): Sha512 {
        checkNotFinished()
        // Before the first change to this object, so that a refused call leaves the message as it was.
        checkRange(data, startIndex, endIndex)
        length += endIndex - startIndex
        var position = startIndex
        if (buffered > 0) {
            // Fill the block that an earlier call started.
            position += minOf(SHA512_BLOCK_SIZE - buffered, endIndex - startIndex)
            data.copyInto(buffer, buffered, startIndex, position)
            buffered += position - startIndex
            if (buffered == SHA512_BLOCK_SIZE) {
                state.addBlocks(buffer, 0, 1)
                buffered = 0
            }
        }
        // Whole blocks go to the state from data itself. Only the bytes after them are copied.
        val blocks = (endIndex - position) / SHA512_BLOCK_SIZE
        state.addBlocks(data, position, blocks)
        position += SHA512_BLOCK_SIZE * blocks
        data.copyInto(buffer, buffered, position, endIndex)
        buffered += endIndex - position
        return this
    }

    /** Ends the message and returns its digest, which has 64 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray {
        checkNotFinished()
        finished = true
        // The padding: a byte 0x80, zeros, and the length of the message in bits as the last 16
        // bytes of a block.
        buffer[buffered++] = 0x80.toByte()
        buffer.fill(0, buffered)
        if (buffered > SHA512_BLOCK_SIZE - LENGTH_SIZE) {
            state.addBlocks(buffer, 0, 1)
            buffer.fill(0)
        }
        // The first eight of the 16 bytes stay 0. Only a message of 2^61 bytes or more needs them.
        buffer.writeLongBE(SHA512_BLOCK_SIZE - Long.SIZE_BYTES, length * 8)
        state.addBlocks(buffer, 0, 1)

        val digest = state.toBytes()
        state.clear()
        buffer.fill(0)
        return digest
    }

    /**
     * A second object that holds the message so far. Bytes that one of the two objects gets
     * afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): Sha512 {
        checkNotFinished()
        val copy = Sha512(state.copy())
        buffer.copyInto(copy.buffer, 0, 0, buffered)
        copy.buffered = buffered
        copy.length = length
        return copy
    }

    private fun checkNotFinished() {
        check(!finished) { "digest() has ended the message of this object" }
    }

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 64

        /** The number of bytes that hold the length of the message in the last block. */
        private const val LENGTH_SIZE = 16
    }
}
