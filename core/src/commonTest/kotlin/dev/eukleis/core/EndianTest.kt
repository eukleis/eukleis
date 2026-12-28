package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(InternalEukleisApi::class)
class EndianTest {
    private val bytes = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x80.toByte(), 0xff.toByte(), 0x00, 0x7f, 0xfe.toByte(), 0x81.toByte(), 0x10, 0xc3.toByte())

    @Test
    fun readsAnIntWithTheFirstByteHighestOrLowest() {
        assertEquals(0x01020304, bytes.readIntBE(0))
        assertEquals(0x80ff007f.toInt(), bytes.readIntBE(4))
        assertEquals(0xfe8110c3.toInt(), bytes.readIntBE(8))
        assertEquals(0x04030201, bytes.readIntLE(0))
        assertEquals(0x7f00ff80, bytes.readIntLE(4))
        assertEquals(0xc31081fe.toInt(), bytes.readIntLE(8))
    }

    @Test
    fun readsEachByteOfAnIntWithoutItsSign() {
        // A byte of 0x80 or more is negative. A read that forgets this sets every bit above it.
        for (position in 0..3) {
            val negative = ByteArray(4) { if (it == position) 0x99.toByte() else (0x11 * (it + 1)).toByte() }
            val bigEndian = intArrayOf(0x99223344.toInt(), 0x11993344, 0x11229944, 0x11223399)[position]
            val littleEndian = intArrayOf(0x44332299, 0x44339911, 0x44992211, 0x99332211.toInt())[position]

            assertEquals(bigEndian, negative.readIntBE(0), "big-endian, byte $position")
            assertEquals(littleEndian, negative.readIntLE(0), "little-endian, byte $position")
        }
    }

    @Test
    fun readsEachHalfOfALongWithoutItsSign() {
        val lowHalfNegative = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x85.toByte(), 0x06, 0x07, 0x08)
        assertEquals(0x0102030485060708L, lowHalfNegative.readLongBE(0))

        val lowHalfNegativeWhenLittleEndian = byteArrayOf(0x01, 0x02, 0x03, 0x84.toByte(), 0x05, 0x06, 0x07, 0x08)
        assertEquals(0x0807060584030201L, lowHalfNegativeWhenLittleEndian.readLongLE(0))
    }

    @Test
    fun writesAnIntAndLeavesTheOtherBytes() {
        val bigEndian = ByteArray(8) { 0x55 }
        bigEndian.writeIntBE(2, 0x80ff017f.toInt())
        assertContentEquals(byteArrayOf(0x55, 0x55, 0x80.toByte(), 0xff.toByte(), 0x01, 0x7f, 0x55, 0x55), bigEndian)

        val littleEndian = ByteArray(8) { 0x55 }
        littleEndian.writeIntLE(2, 0x80ff017f.toInt())
        assertContentEquals(byteArrayOf(0x55, 0x55, 0x7f, 0x01, 0xff.toByte(), 0x80.toByte(), 0x55, 0x55), littleEndian)
    }

    @Test
    fun readsALongWithTheFirstByteHighestOrLowest() {
        assertEquals(0x0102030480ff007fL, bytes.readLongBE(0))
        assertEquals(0x80ff007ffe8110c3uL.toLong(), bytes.readLongBE(4))
        assertEquals(0x7f00ff8004030201L, bytes.readLongLE(0))
        assertEquals(0xc31081fe7f00ff80uL.toLong(), bytes.readLongLE(4))
    }

    @Test
    fun writesALongAndLeavesTheOtherBytes() {
        val bigEndian = ByteArray(12) { 0x55 }
        bigEndian.writeLongBE(2, 0x80ff017ffe8110c3uL.toLong())
        assertContentEquals(
            byteArrayOf(0x55, 0x55, 0x80.toByte(), 0xff.toByte(), 0x01, 0x7f, 0xfe.toByte(), 0x81.toByte(), 0x10, 0xc3.toByte(), 0x55, 0x55),
            bigEndian,
        )

        val littleEndian = ByteArray(12) { 0x55 }
        littleEndian.writeLongLE(2, 0x80ff017ffe8110c3uL.toLong())
        assertContentEquals(
            byteArrayOf(0x55, 0x55, 0xc3.toByte(), 0x10, 0x81.toByte(), 0xfe.toByte(), 0x7f, 0x01, 0xff.toByte(), 0x80.toByte(), 0x55, 0x55),
            littleEndian,
        )
    }

    @Test
    fun rejectsARangeThatDoesNotFitAndWritesNothing() {
        val array = ByteArray(8) { 0x55 }

        // 4 is the last offset where four bytes fit, and 0 is the only one where eight do.
        for (offset in listOf(-1, 5, 8, Int.MAX_VALUE, Int.MIN_VALUE)) {
            val message = "4 bytes at offset $offset do not fit in an array of 8 bytes"
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readIntBE(offset) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readIntLE(offset) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeIntBE(offset, -1) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeIntLE(offset, -1) }.message)
        }
        for (offset in listOf(-1, 1, 4, 8, Int.MAX_VALUE, Int.MIN_VALUE)) {
            val message = "8 bytes at offset $offset do not fit in an array of 8 bytes"
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readLongBE(offset) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readLongLE(offset) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeLongBE(offset, -1) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeLongLE(offset, -1) }.message)
        }

        assertContentEquals(ByteArray(8) { 0x55 }, array)
    }

    @Test
    fun rejectsAnArrayShorterThanTheNumber() {
        // No offset fits, and offset 0 is the one that a check without the array's length lets pass.
        for (size in listOf(0, 3)) {
            val array = ByteArray(size)
            val message = "4 bytes at offset 0 do not fit in an array of $size bytes"
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readIntBE(0) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readIntLE(0) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeIntBE(0, -1) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeIntLE(0, -1) }.message)
            assertContentEquals(ByteArray(size), array)
        }
        for (size in listOf(0, 7)) {
            val array = ByteArray(size)
            val message = "8 bytes at offset 0 do not fit in an array of $size bytes"
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readLongBE(0) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.readLongLE(0) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeLongBE(0, -1) }.message)
            assertEquals(message, assertFailsWith<IndexOutOfBoundsException> { array.writeLongLE(0, -1) }.message)
            assertContentEquals(ByteArray(size), array)
        }
    }
}
