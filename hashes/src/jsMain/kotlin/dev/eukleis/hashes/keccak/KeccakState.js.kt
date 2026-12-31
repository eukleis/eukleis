@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes.keccak

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntLE
import dev.eukleis.core.writeIntLE

private const val ROUNDS = 24

/** The even and the odd bits of the [ROUND_CONSTANTS]. */
private val EVEN_ROUND_CONSTANTS = roundConstants(::evenBits)
private val ODD_ROUND_CONSTANTS = roundConstants(::oddBits)

private fun roundConstants(bitsOf: (low: Int, high: Int) -> Int) = IntArray(ROUNDS) { round ->
    val constant = ROUND_CONSTANTS[round]
    bitsOf(separateBits(constant.toInt()), separateBits((constant ushr 32).toInt()))
}

/**
 * A lane is two numbers: one with its even bits and one with its odd bits. A rotation of the lane
 * is then a rotation of each number, and for an odd distance the two change places.
 */
internal actual class KeccakState private constructor(
    /** The even bits of lane x + 5y, which is A[x, y] of FIPS 202, at 2(x + 5y), and the odd bits after them. */
    private val halves: IntArray,
) {
    actual constructor() : this(IntArray(50))

    /** Each second round writes to this array, and the round after it writes back. */
    private val otherHalves = IntArray(50)

    actual fun xor(bytes: ByteArray, offset: Int, size: Int) {
        for (lane in 0 until size / 8) {
            val low = separateBits(bytes.readIntLE(offset + 8 * lane))
            val high = separateBits(bytes.readIntLE(offset + 8 * lane + 4))
            halves[2 * lane] = halves[2 * lane] xor evenBits(low, high)
            halves[2 * lane + 1] = halves[2 * lane + 1] xor oddBits(low, high)
        }
    }

    /**
     * The names c and d are those of section 3.2 of FIPS 202. An e after them stands for the even bits,
     * and an o for the odd bits. b0 to b4 are a row of lanes after the steps ρ and π, for which the
     * Keccak Team's summary of the function has the name B. The array b gets the lanes after the round.
     *
     * A round computes the parities c of the columns for the round after it, from the lanes that it
     * writes. Reading all lanes once more for them is slower.
     */
    actual fun permute() {
        val evenConstants = EVEN_ROUND_CONSTANTS
        val oddConstants = ODD_ROUND_CONSTANTS
        var a = halves
        var b = otherHalves
        var ce0 = a[0] xor a[10] xor a[20] xor a[30] xor a[40]
        var ce1 = a[2] xor a[12] xor a[22] xor a[32] xor a[42]
        var ce2 = a[4] xor a[14] xor a[24] xor a[34] xor a[44]
        var ce3 = a[6] xor a[16] xor a[26] xor a[36] xor a[46]
        var ce4 = a[8] xor a[18] xor a[28] xor a[38] xor a[48]
        var co0 = a[1] xor a[11] xor a[21] xor a[31] xor a[41]
        var co1 = a[3] xor a[13] xor a[23] xor a[33] xor a[43]
        var co2 = a[5] xor a[15] xor a[25] xor a[35] xor a[45]
        var co3 = a[7] xor a[17] xor a[27] xor a[37] xor a[47]
        var co4 = a[9] xor a[19] xor a[29] xor a[39] xor a[49]
        for (round in 0 until ROUNDS) {
            val de0 = ce4 xor co1.rotateLeft(1)
            val de1 = ce0 xor co2.rotateLeft(1)
            val de2 = ce1 xor co3.rotateLeft(1)
            val de3 = ce2 xor co4.rotateLeft(1)
            val de4 = ce3 xor co0.rotateLeft(1)
            val do0 = co4 xor ce1
            val do1 = co0 xor ce2
            val do2 = co1 xor ce3
            val do3 = co2 xor ce4
            val do4 = co3 xor ce0

            // The even bits of the lanes
            var b0 = a[0] xor de0
            var b1 = (a[12] xor de1).rotateLeft(22)
            var b2 = (a[25] xor do2).rotateLeft(22)
            var b3 = (a[37] xor do3).rotateLeft(11)
            var b4 = (a[48] xor de4).rotateLeft(7)
            ce0 = b.put(0, b0 xor (b1.inv() and b2) xor evenConstants[round])
            ce1 = b.put(2, b1 xor (b2.inv() and b3))
            ce2 = b.put(4, b2 xor (b3.inv() and b4))
            ce3 = b.put(6, b3 xor (b4.inv() and b0))
            ce4 = b.put(8, b4 xor (b0.inv() and b1))

            b0 = (a[6] xor de3).rotateLeft(14)
            b1 = (a[18] xor de4).rotateLeft(10)
            b2 = (a[21] xor do0).rotateLeft(2)
            b3 = (a[33] xor do1).rotateLeft(23)
            b4 = (a[45] xor do2).rotateLeft(31)
            ce0 = ce0 xor b.put(10, b0 xor (b1.inv() and b2))
            ce1 = ce1 xor b.put(12, b1 xor (b2.inv() and b3))
            ce2 = ce2 xor b.put(14, b2 xor (b3.inv() and b4))
            ce3 = ce3 xor b.put(16, b3 xor (b4.inv() and b0))
            ce4 = ce4 xor b.put(18, b4 xor (b0.inv() and b1))

            b0 = (a[3] xor do1).rotateLeft(1)
            b1 = (a[14] xor de2).rotateLeft(3)
            b2 = (a[27] xor do3).rotateLeft(13)
            b3 = (a[38] xor de4).rotateLeft(4)
            b4 = (a[40] xor de0).rotateLeft(9)
            ce0 = ce0 xor b.put(20, b0 xor (b1.inv() and b2))
            ce1 = ce1 xor b.put(22, b1 xor (b2.inv() and b3))
            ce2 = ce2 xor b.put(24, b2 xor (b3.inv() and b4))
            ce3 = ce3 xor b.put(26, b3 xor (b4.inv() and b0))
            ce4 = ce4 xor b.put(28, b4 xor (b0.inv() and b1))

            b0 = (a[9] xor do4).rotateLeft(14)
            b1 = (a[10] xor de0).rotateLeft(18)
            b2 = (a[22] xor de1).rotateLeft(5)
            b3 = (a[35] xor do2).rotateLeft(8)
            b4 = (a[46] xor de3).rotateLeft(28)
            ce0 = ce0 xor b.put(30, b0 xor (b1.inv() and b2))
            ce1 = ce1 xor b.put(32, b1 xor (b2.inv() and b3))
            ce2 = ce2 xor b.put(34, b2 xor (b3.inv() and b4))
            ce3 = ce3 xor b.put(36, b3 xor (b4.inv() and b0))
            ce4 = ce4 xor b.put(38, b4 xor (b0.inv() and b1))

            b0 = (a[4] xor de2).rotateLeft(31)
            b1 = (a[17] xor do3).rotateLeft(28)
            b2 = (a[29] xor do4).rotateLeft(20)
            b3 = (a[31] xor do0).rotateLeft(21)
            b4 = (a[42] xor de1).rotateLeft(1)
            ce0 = ce0 xor b.put(40, b0 xor (b1.inv() and b2))
            ce1 = ce1 xor b.put(42, b1 xor (b2.inv() and b3))
            ce2 = ce2 xor b.put(44, b2 xor (b3.inv() and b4))
            ce3 = ce3 xor b.put(46, b3 xor (b4.inv() and b0))
            ce4 = ce4 xor b.put(48, b4 xor (b0.inv() and b1))

            // The odd bits of the lanes
            b0 = a[1] xor do0
            b1 = (a[13] xor do1).rotateLeft(22)
            b2 = (a[24] xor de2).rotateLeft(21)
            b3 = (a[36] xor de3).rotateLeft(10)
            b4 = (a[49] xor do4).rotateLeft(7)
            co0 = b.put(1, b0 xor (b1.inv() and b2) xor oddConstants[round])
            co1 = b.put(3, b1 xor (b2.inv() and b3))
            co2 = b.put(5, b2 xor (b3.inv() and b4))
            co3 = b.put(7, b3 xor (b4.inv() and b0))
            co4 = b.put(9, b4 xor (b0.inv() and b1))

            b0 = (a[7] xor do3).rotateLeft(14)
            b1 = (a[19] xor do4).rotateLeft(10)
            b2 = (a[20] xor de0).rotateLeft(1)
            b3 = (a[32] xor de1).rotateLeft(22)
            b4 = (a[44] xor de2).rotateLeft(30)
            co0 = co0 xor b.put(11, b0 xor (b1.inv() and b2))
            co1 = co1 xor b.put(13, b1 xor (b2.inv() and b3))
            co2 = co2 xor b.put(15, b2 xor (b3.inv() and b4))
            co3 = co3 xor b.put(17, b3 xor (b4.inv() and b0))
            co4 = co4 xor b.put(19, b4 xor (b0.inv() and b1))

            b0 = a[2] xor de1
            b1 = (a[15] xor do2).rotateLeft(3)
            b2 = (a[26] xor de3).rotateLeft(12)
            b3 = (a[39] xor do4).rotateLeft(4)
            b4 = (a[41] xor do0).rotateLeft(9)
            co0 = co0 xor b.put(21, b0 xor (b1.inv() and b2))
            co1 = co1 xor b.put(23, b1 xor (b2.inv() and b3))
            co2 = co2 xor b.put(25, b2 xor (b3.inv() and b4))
            co3 = co3 xor b.put(27, b3 xor (b4.inv() and b0))
            co4 = co4 xor b.put(29, b4 xor (b0.inv() and b1))

            b0 = (a[8] xor de4).rotateLeft(13)
            b1 = (a[11] xor do0).rotateLeft(18)
            b2 = (a[23] xor do1).rotateLeft(5)
            b3 = (a[34] xor de2).rotateLeft(7)
            b4 = (a[47] xor do3).rotateLeft(28)
            co0 = co0 xor b.put(31, b0 xor (b1.inv() and b2))
            co1 = co1 xor b.put(33, b1 xor (b2.inv() and b3))
            co2 = co2 xor b.put(35, b2 xor (b3.inv() and b4))
            co3 = co3 xor b.put(37, b3 xor (b4.inv() and b0))
            co4 = co4 xor b.put(39, b4 xor (b0.inv() and b1))

            b0 = (a[5] xor do2).rotateLeft(31)
            b1 = (a[16] xor de3).rotateLeft(27)
            b2 = (a[28] xor de4).rotateLeft(19)
            b3 = (a[30] xor de0).rotateLeft(20)
            b4 = (a[43] xor do1).rotateLeft(1)
            co0 = co0 xor b.put(41, b0 xor (b1.inv() and b2))
            co1 = co1 xor b.put(43, b1 xor (b2.inv() and b3))
            co2 = co2 xor b.put(45, b2 xor (b3.inv() and b4))
            co3 = co3 xor b.put(47, b3 xor (b4.inv() and b0))
            co4 = co4 xor b.put(49, b4 xor (b0.inv() and b1))

            val written = b
            b = a
            a = written
        }
    }

    /** Writes [value] to [index] and returns it. */
    @Suppress("NOTHING_TO_INLINE")
    private inline fun IntArray.put(index: Int, value: Int): Int {
        this[index] = value
        return value
    }

    actual fun copyInto(bytes: ByteArray, offset: Int, size: Int) {
        for (lane in 0 until size / 8) {
            val even = halves[2 * lane]
            val odd = halves[2 * lane + 1]
            bytes.writeIntLE(offset + 8 * lane, mixBits((even and 0xffff) or (odd shl 16)))
            bytes.writeIntLE(offset + 8 * lane + 4, mixBits((even ushr 16) or (odd and 0xffff0000.toInt())))
        }
    }

    actual fun copy(): KeccakState = KeccakState(halves.copyOf())

    actual fun clear() {
        halves.fill(0)
        // The state can be computed from that of the round before.
        otherHalves.fill(0)
    }
}
