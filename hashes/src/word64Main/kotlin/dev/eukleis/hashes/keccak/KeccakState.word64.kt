package dev.eukleis.hashes.keccak

internal actual class KeccakState private constructor(
    /** Lane x + 5y is A[x, y] of FIPS 202. */
    private val lanes: LongArray,
) {
    actual constructor() : this(LongArray(25))

    actual fun xor(bytes: ByteArray, offset: Int, size: Int) {
        for (index in 0 until size / 8) lanes[index] = lanes[index] xor longLE(bytes, offset + 8 * index)
    }

    /**
     * The names c and d are those of section 3.2 of FIPS 202. b holds the lanes after the steps ρ and
     * π, as in the Keccak Team's summary of the function.
     *
     * The lanes are local variables, and each step of a round is written out, because loops over the
     * array are many times slower. The rounds stay a loop: HotSpot does not compile a method of
     * more than 8,000 bytes.
     */
    actual fun permute() {
        val a = lanes
        var a0 = a[0]
        var a1 = a[1]
        var a2 = a[2]
        var a3 = a[3]
        var a4 = a[4]
        var a5 = a[5]
        var a6 = a[6]
        var a7 = a[7]
        var a8 = a[8]
        var a9 = a[9]
        var a10 = a[10]
        var a11 = a[11]
        var a12 = a[12]
        var a13 = a[13]
        var a14 = a[14]
        var a15 = a[15]
        var a16 = a[16]
        var a17 = a[17]
        var a18 = a[18]
        var a19 = a[19]
        var a20 = a[20]
        var a21 = a[21]
        var a22 = a[22]
        var a23 = a[23]
        var a24 = a[24]
        for (constant in ROUND_CONSTANTS) {
            val c0 = a0 xor a5 xor a10 xor a15 xor a20
            val c1 = a1 xor a6 xor a11 xor a16 xor a21
            val c2 = a2 xor a7 xor a12 xor a17 xor a22
            val c3 = a3 xor a8 xor a13 xor a18 xor a23
            val c4 = a4 xor a9 xor a14 xor a19 xor a24
            val d0 = c4 xor c1.rotateLeft(1)
            val d1 = c0 xor c2.rotateLeft(1)
            val d2 = c1 xor c3.rotateLeft(1)
            val d3 = c2 xor c4.rotateLeft(1)
            val d4 = c3 xor c0.rotateLeft(1)

            val b0 = a0 xor d0
            val b1 = (a6 xor d1).rotateLeft(44)
            val b2 = (a12 xor d2).rotateLeft(43)
            val b3 = (a18 xor d3).rotateLeft(21)
            val b4 = (a24 xor d4).rotateLeft(14)
            val b5 = (a3 xor d3).rotateLeft(28)
            val b6 = (a9 xor d4).rotateLeft(20)
            val b7 = (a10 xor d0).rotateLeft(3)
            val b8 = (a16 xor d1).rotateLeft(45)
            val b9 = (a22 xor d2).rotateLeft(61)
            val b10 = (a1 xor d1).rotateLeft(1)
            val b11 = (a7 xor d2).rotateLeft(6)
            val b12 = (a13 xor d3).rotateLeft(25)
            val b13 = (a19 xor d4).rotateLeft(8)
            val b14 = (a20 xor d0).rotateLeft(18)
            val b15 = (a4 xor d4).rotateLeft(27)
            val b16 = (a5 xor d0).rotateLeft(36)
            val b17 = (a11 xor d1).rotateLeft(10)
            val b18 = (a17 xor d2).rotateLeft(15)
            val b19 = (a23 xor d3).rotateLeft(56)
            val b20 = (a2 xor d2).rotateLeft(62)
            val b21 = (a8 xor d3).rotateLeft(55)
            val b22 = (a14 xor d4).rotateLeft(39)
            val b23 = (a15 xor d0).rotateLeft(41)
            val b24 = (a21 xor d1).rotateLeft(2)

            a0 = b0 xor (b1.inv() and b2) xor constant
            a1 = b1 xor (b2.inv() and b3)
            a2 = b2 xor (b3.inv() and b4)
            a3 = b3 xor (b4.inv() and b0)
            a4 = b4 xor (b0.inv() and b1)
            a5 = b5 xor (b6.inv() and b7)
            a6 = b6 xor (b7.inv() and b8)
            a7 = b7 xor (b8.inv() and b9)
            a8 = b8 xor (b9.inv() and b5)
            a9 = b9 xor (b5.inv() and b6)
            a10 = b10 xor (b11.inv() and b12)
            a11 = b11 xor (b12.inv() and b13)
            a12 = b12 xor (b13.inv() and b14)
            a13 = b13 xor (b14.inv() and b10)
            a14 = b14 xor (b10.inv() and b11)
            a15 = b15 xor (b16.inv() and b17)
            a16 = b16 xor (b17.inv() and b18)
            a17 = b17 xor (b18.inv() and b19)
            a18 = b18 xor (b19.inv() and b15)
            a19 = b19 xor (b15.inv() and b16)
            a20 = b20 xor (b21.inv() and b22)
            a21 = b21 xor (b22.inv() and b23)
            a22 = b22 xor (b23.inv() and b24)
            a23 = b23 xor (b24.inv() and b20)
            a24 = b24 xor (b20.inv() and b21)
        }
        a[0] = a0
        a[1] = a1
        a[2] = a2
        a[3] = a3
        a[4] = a4
        a[5] = a5
        a[6] = a6
        a[7] = a7
        a[8] = a8
        a[9] = a9
        a[10] = a10
        a[11] = a11
        a[12] = a12
        a[13] = a13
        a[14] = a14
        a[15] = a15
        a[16] = a16
        a[17] = a17
        a[18] = a18
        a[19] = a19
        a[20] = a20
        a[21] = a21
        a[22] = a22
        a[23] = a23
        a[24] = a24
    }

    actual fun copyInto(bytes: ByteArray, offset: Int, size: Int) {
        for (index in 0 until size / 8) setLongLE(bytes, offset + 8 * index, lanes[index])
    }

    actual fun copy(): KeccakState = KeccakState(lanes.copyOf())

    actual fun clear() {
        lanes.fill(0)
    }
}

/** The eight bytes from [offset] as a number, with the lowest byte first. */
private fun longLE(bytes: ByteArray, offset: Int): Long =
    (bytes[offset].toLong() and 0xff) or
        ((bytes[offset + 1].toLong() and 0xff) shl 8) or
        ((bytes[offset + 2].toLong() and 0xff) shl 16) or
        ((bytes[offset + 3].toLong() and 0xff) shl 24) or
        ((bytes[offset + 4].toLong() and 0xff) shl 32) or
        ((bytes[offset + 5].toLong() and 0xff) shl 40) or
        ((bytes[offset + 6].toLong() and 0xff) shl 48) or
        (bytes[offset + 7].toLong() shl 56)

/**
 * Writes [value] to the eight bytes from [offset], with the lowest byte first. `writeLongLE` of
 * `core` does the same, but it is slower on Wasm and native.
 */
private fun setLongLE(bytes: ByteArray, offset: Int, value: Long) {
    bytes[offset] = value.toByte()
    bytes[offset + 1] = (value ushr 8).toByte()
    bytes[offset + 2] = (value ushr 16).toByte()
    bytes[offset + 3] = (value ushr 24).toByte()
    bytes[offset + 4] = (value ushr 32).toByte()
    bytes[offset + 5] = (value ushr 40).toByte()
    bytes[offset + 6] = (value ushr 48).toByte()
    bytes[offset + 7] = (value ushr 56).toByte()
}
