@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.pq.mlkem

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.hashes.Shake128
import dev.eukleis.hashes.shake256

// Section 4.2.2 of FIPS 203.

/** The number of bytes in a block of SHAKE128. */
private const val BLOCK_SIZE = 168

/**
 * Writes 256 numbers from 0 to q - 1 to [numbers], from [start]. They come from the SHAKE128 output
 * for [seed]: algorithm 7, SampleNTT.
 *
 * The time depends on the numbers. Anyone can compute the matrix that they belong to, because its
 * seed is a part of the public key.
 */
internal fun sampleUniformVariableTime(seed: ByteArray, numbers: ShortArray, start: Int) {
    val shake = Shake128().update(seed)
    // Three blocks have 336 numbers of 12 bits, and 19 % of them are q or more. So they are enough
    // for most seeds.
    val output = ByteArray(3 * BLOCK_SIZE)
    var size = output.size
    var next = start
    val end = start + N
    while (next < end) {
        shake.squeezeInto(output, 0, size)
        for (index in 0 until size step 3) {
            val middle = output[index + 1].toInt() and 0xff
            val first = (output[index].toInt() and 0xff) or ((middle and 15) shl 8)
            val second = (middle shr 4) or ((output[index + 2].toInt() and 0xff) shl 4)
            if (first < Q && next < end) numbers[next++] = first.toShort()
            if (second < Q && next < end) numbers[next++] = second.toShort()
        }
        size = BLOCK_SIZE
    }
}

/**
 * Writes 256 numbers from -[eta] to [eta] to [numbers], from [start]. They come from the 64 · [eta]
 * bytes of [bytes]: algorithm 8, SamplePolyCBD. [eta] is 2 or 3.
 *
 * Each number is the sum of [eta] bits minus the sum of the next [eta] bits.
 */
internal fun setToNoise(eta: Int, bytes: ByteArray, numbers: IntArray, start: Int) {
    if (eta == 2) {
        for (index in 0 until N / 2) {
            val bits = bytes[index].toInt()
            // four sums of two bits
            val sums = (bits and 0x55) + ((bits shr 1) and 0x55)
            numbers[start + 2 * index] = (sums and 3) - ((sums shr 2) and 3)
            numbers[start + 2 * index + 1] = ((sums shr 4) and 3) - ((sums shr 6) and 3)
        }
    } else {
        for (index in 0 until N / 4) {
            val bits = (bytes[3 * index].toInt() and 0xff) or
                ((bytes[3 * index + 1].toInt() and 0xff) shl 8) or
                ((bytes[3 * index + 2].toInt() and 0xff) shl 16)
            // eight sums of three bits
            val sums = (bits and 0x249249) + ((bits shr 1) and 0x249249) + ((bits shr 2) and 0x249249)
            for (number in 0 until 4) {
                numbers[start + 4 * index + number] = ((sums shr (6 * number)) and 7) - ((sums shr (6 * number + 3)) and 7)
            }
        }
    }
}

/** The polynomials of small numbers for the secret seed of 32 bytes that [bytes] hold from [start]. */
internal class Noise(bytes: ByteArray, start: Int) {
    /** The seed and the index of the next polynomial. */
    private val input = ByteArray(SEED_SIZE + 1)

    init {
        bytes.copyInto(input, 0, start, start + SEED_SIZE)
    }

    /** Writes the next polynomial to [numbers], from [startOfNumbers], with numbers from -[eta] to [eta]. */
    fun next(eta: Int, numbers: IntArray, startOfNumbers: Int) {
        val output = shake256(input, 64 * eta)
        setToNoise(eta, output, numbers, startOfNumbers)
        output.fill(0)
        input[SEED_SIZE]++
    }

    fun clear() = input.fill(0)
}
