package dev.eukleis.core

import dev.eukleis.testkit.HeapDump
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class HexClearingTest {
    @Test
    fun bytesToHexLeavesNoArrayOfDigits() {
        val key = ByteArray(32) { it.toByte() }

        val heap = HeapDump.after { bytesToHex(key) }

        // Not the text itself, which is the result. A string is another kind of array on the heap.
        assertFalse(bytesToHex(key).toList() in heap.charArrays(64), "the heap holds the digits")
    }

    @Test
    fun hexToBytesLeavesNoBytesOfATextThatIsNotValid() {
        // A key of 32 bytes with a slip in the last digit
        val text = "a1".repeat(31) + "0x"

        val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { hexToBytes(text) } }

        val firstBytes = List(31) { 0xa1.toByte() }
        assertEquals(emptyList(), heap.byteArrays(32).filter { it.take(31) == firstBytes })
    }
}
