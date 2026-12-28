package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConstantTimeTest {
    @Test
    fun findsArraysWithTheSameBytesEqual() {
        assertTrue(equalBytes(byteArrayOf(1, -2, 3, 0, 127, -128), byteArrayOf(1, -2, 3, 0, 127, -128)))
        assertTrue(equalBytes(ByteArray(0), ByteArray(0)))
    }

    @Test
    fun findsADifferenceInAnyOneBit() {
        val bytes = ByteArray(33) { (it * 7 + 1).toByte() }

        for (index in bytes.indices) {
            for (bit in 0..7) {
                val other = bytes.copyOf()
                other[index] = (other[index].toInt() xor (1 shl bit)).toByte()

                assertFalse(equalBytes(bytes, other), "byte $index, bit $bit")
                assertFalse(equalBytes(other, bytes), "byte $index, bit $bit, arguments swapped")
            }
        }
    }

    @Test
    fun findsTwoDifferencesInTheSameBitUnequal() {
        // The differences cancel out in code that combines them with xor or with a sum.
        assertFalse(equalBytes(byteArrayOf(1, 1), byteArrayOf(0, 0)))
        assertFalse(equalBytes(byteArrayOf(1, -1), byteArrayOf(0, 0)))
    }

    @Test
    fun findsArraysOfDifferentLengthsUnequal() {
        assertFalse(equalBytes(byteArrayOf(1, 2), byteArrayOf(1, 2, 0)))
        assertFalse(equalBytes(byteArrayOf(1, 2, 0), byteArrayOf(1, 2)))
        assertFalse(equalBytes(ByteArray(0), byteArrayOf(0)))
    }
}
