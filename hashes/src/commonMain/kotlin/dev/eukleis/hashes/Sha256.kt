// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass
@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.writeIntBE
import dev.eukleis.core.writeLongBE
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmSynthetic

/** The SHA-256 digest of [data], which has 32 bytes. */
public fun sha256(data: ByteArray): ByteArray = Sha256().update(data).digest()

/**
 * Computes the SHA-256 digest of a message that arrives in parts.
 *
 * ```
 * val digest = Sha256().update(header).update(body).digest()
 * ```
 *
 * The result is the digest that [sha256] gives for the parts joined into one array.
 *
 * One object hashes one message. After [digest], a call of [update], [digest] or [copy] throws an
 * [IllegalStateException]. Two threads must not use one object at the same time.
 *
 * [digest] overwrites the bytes of the message that the object holds, and the state that it
 * derived from them, with zeros. The runtime can have left copies of both in memory.
 */
public class Sha256 {
    private val state = INITIAL_STATE.copyOf()

    /** The bytes after the last whole block, of which there are [buffered]. */
    private val buffer = ByteArray(BLOCK_SIZE)
    private var buffered = 0

    /** The last 16 of the 64 words that [compress] derives from one block. No round needs more. */
    private val schedule = IntArray(16)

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
    public fun update(data: ByteArray): Sha256 = update(data, 0, data.size)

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
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): Sha256 {
        checkNotFinished()
        // Before the first change to this object, so that a refused call leaves the message as it
        // was. compress relies on this check, because Kotlin/JS does not check array indices.
        if (startIndex < 0 || startIndex > endIndex || endIndex > data.size) {
            throw IndexOutOfBoundsException("no bytes from $startIndex to $endIndex in an array of ${data.size} bytes")
        }
        length += endIndex - startIndex
        var position = startIndex
        if (buffered > 0) {
            // Fill the block that an earlier call started.
            position += minOf(BLOCK_SIZE - buffered, endIndex - startIndex)
            data.copyInto(buffer, buffered, startIndex, position)
            buffered += position - startIndex
            if (buffered == BLOCK_SIZE) {
                compress(buffer, 0)
                buffered = 0
            }
        }
        // Whole blocks go to compress from data itself. Only the bytes after them are copied.
        while (endIndex - position >= BLOCK_SIZE) {
            compress(data, position)
            position += BLOCK_SIZE
        }
        data.copyInto(buffer, buffered, position, endIndex)
        buffered += endIndex - position
        // The last block can be computed from these words. In HmacSha256, that can be the key.
        schedule.fill(0)
        return this
    }

    /** Ends the message and returns its digest, which has 32 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray {
        checkNotFinished()
        finished = true
        // The padding: a byte 0x80, zeros, and the length of the message in bits as the last
        // eight bytes of a block.
        buffer[buffered++] = 0x80.toByte()
        buffer.fill(0, buffered)
        if (buffered > BLOCK_SIZE - LENGTH_SIZE) {
            compress(buffer, 0)
            buffer.fill(0)
        }
        buffer.writeLongBE(BLOCK_SIZE - LENGTH_SIZE, length * 8)
        compress(buffer, 0)

        val digest = ByteArray(OUTPUT_SIZE)
        for (index in state.indices) digest.writeIntBE(4 * index, state[index])
        state.fill(0)
        buffer.fill(0)
        schedule.fill(0)
        return digest
    }

    /**
     * A second object that holds the message so far. Bytes that one of the two objects gets
     * afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): Sha256 {
        checkNotFinished()
        val copy = Sha256()
        state.copyInto(copy.state)
        buffer.copyInto(copy.buffer, 0, 0, buffered)
        copy.buffered = buffered
        copy.length = length
        return copy
    }

    private fun checkNotFinished() {
        check(!finished) { "digest() has ended the message of this object" }
    }

    /**
     * Adds the block of [data] that starts at [offset] to [state]. Section 6.2.2 of FIPS 180-4
     * defines the steps and the names a to h.
     */
    private fun compress(data: ByteArray, offset: Int) {
        val k = ROUND_CONSTANTS
        val w = schedule
        for (t in w.indices) {
            // readIntBE of core does the same, but checks its range again for each word.
            val at = offset + 4 * t
            w[t] = (data[at].toInt() shl 24) or
                ((data[at + 1].toInt() and 0xff) shl 16) or
                ((data[at + 2].toInt() and 0xff) shl 8) or
                (data[at + 3].toInt() and 0xff)
        }

        var a = state[0]
        var b = state[1]
        var c = state[2]
        var d = state[3]
        var e = state[4]
        var f = state[5]
        var g = state[6]
        var h = state[7]
        for (t in k.indices) {
            if (t >= 16) {
                // Word t replaces word t - 16, which no later round needs.
                val w15 = w[(t - 15) and 15]
                val w2 = w[(t - 2) and 15]
                val sigma0 = w15.rotateRight(7) xor w15.rotateRight(18) xor (w15 ushr 3)
                val sigma1 = w2.rotateRight(17) xor w2.rotateRight(19) xor (w2 ushr 10)
                w[t and 15] += sigma0 + w[(t - 7) and 15] + sigma1
            }
            val sum1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
            // Ch of FIPS 180-4 with one operation less: the bits of f where e is 1, else of g.
            val choice = g xor (e and (f xor g))
            val t1 = h + sum1 + choice + k[t] + w[t and 15]
            val sum0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
            // Maj of FIPS 180-4 with one operation less: each bit that two of a, b and c share.
            val majority = (a and b) xor (c and (a xor b))
            h = g
            g = f
            f = e
            e = d + t1
            d = c
            c = b
            b = a
            a = t1 + sum0 + majority
        }
        state[0] += a
        state[1] += b
        state[2] += c
        state[3] += d
        state[4] += e
        state[5] += f
        state[6] += g
        state[7] += h
    }

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 32

        /** The number of bytes in one block of the message, which HMAC needs to know. */
        // Kotlin compiles an internal constant to a public field. @JvmSynthetic hides it from Java code.
        @JvmSynthetic
        internal const val BLOCK_SIZE: Int = 64

        /** The number of bytes that hold the length of the message in the last block. */
        private const val LENGTH_SIZE = 8

        /** H(0) of section 5.3.3 of FIPS 180-4. */
        private val INITIAL_STATE = intArrayOf(
            0x6a09e667, 0xbb67ae85.toInt(), 0x3c6ef372, 0xa54ff53a.toInt(),
            0x510e527f, 0x9b05688c.toInt(), 0x1f83d9ab, 0x5be0cd19,
        )

        /** K of section 4.2.2 of FIPS 180-4. */
        private val ROUND_CONSTANTS = intArrayOf(
            0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(),
            0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
            0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3,
            0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
            0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc,
            0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
            0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(),
            0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
            0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
            0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
            0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(),
            0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
            0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
            0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
            0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(),
            0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt(),
        )
    }
}
