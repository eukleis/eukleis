package dev.eukleis.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HexTest {
    @Test
    fun writesEachByteAsTwoLowercaseDigits() {
        val bytes = byteArrayOf(0x00, 0x01, 0x09, 0x0a, 0x0f, 0x10, 0x7f, -0x80, 0x9b.toByte(), 0xcd.toByte(), 0xef.toByte(), -1)

        assertEquals("0001090a0f107f809bcdefff", bytesToHex(bytes))
    }

    @Test
    fun writesEveryByteValueAsTheStandardLibraryDoes() {
        val everyValue = ByteArray(256) { it.toByte() }

        assertEquals(everyValue.toHexString(), bytesToHex(everyValue))
    }

    @Test
    fun writesNoBytesAsAnEmptyString() {
        assertEquals("", bytesToHex(ByteArray(0)))
    }

    @Test
    fun readsDigitsOfEitherCase() {
        val expected = byteArrayOf(0x00, 0x01, 0x09, 0x0a, 0x0f, 0x10, 0x7f, -0x80, 0x9b.toByte(), 0xcd.toByte(), 0xef.toByte(), -1)

        assertContentEquals(expected, hexToBytes("0001090a0F107f809BcDeFff"))
    }

    @Test
    fun rejectsAnOddNumberOfCharacters() {
        val error = assertFailsWith<IllegalArgumentException> { hexToBytes("abc") }

        assertEquals("a hex string has two digits for each byte, but this one has 3 characters", error.message)
    }

    @Test
    fun namesTheFirstOfTwoCharactersThatAreNotHexDigits() {
        val error = assertFailsWith<IllegalArgumentException> { hexToBytes("00zz") }

        assertEquals(
            "a hex string has only the digits 0-9, a-f and A-F, but the character at index 2 is not one of them",
            error.message,
        )
    }

    @Test
    fun readsEveryHexDigitAndRejectsOtherCharacters() {
        val values = buildMap {
            "0123456789".forEachIndexed { index, digit -> put(digit, index) }
            "abcdef".forEachIndexed { index, digit -> put(digit, 10 + index) }
            "ABCDEF".forEachIndexed { index, digit -> put(digit, 10 + index) }
        }
        // Every 16-bit character would take seconds on some targets, because each rejection is an exception.
        val codes = buildSet {
            // ASCII, Latin-1 and the block after it. They hold every hex digit and its neighbours.
            addAll(0..0x17F)
            // A hex digit with higher bits set, which code that looks at the low bits alone takes for the digit.
            for (digit in values.keys) {
                for (bit in 7..15) add(digit.code or (1 shl bit))
                add(digit.code or 0xFF00)
            }
            // Digits and letters of other scripts: Arabic-Indic 0 and 9, the Kelvin sign, full-width 0, 9, A, F, a and f.
            addAll(listOf(0x0660, 0x0669, 0x212A, 0xFF10, 0xFF19, 0xFF21, 0xFF26, 0xFF41, 0xFF46))
            add(0xFFFF)
        }

        for (code in codes) {
            val char = code.toChar()
            val value = values[char]
            if (value != null) {
                // As the high digit of the first byte, then as the low digit of the second.
                val expected = byteArrayOf((value shl 4).toByte(), value.toByte())
                assertContentEquals(expected, hexToBytes("${char}00$char"), "character $code")
            } else {
                // As the high digit and as the low digit, beside 0.
                assertRejects("00${char}0", position = 2, code)
                assertRejects("000$char", position = 3, code)
                // Beside f, the digit with the highest value. A check that adds the values of the
                // two digits takes the pair for a byte.
                assertRejects("${char}f", position = 0, code)
                assertRejects("f$char", position = 1, code)
            }
        }
    }

    private fun assertRejects(hex: String, position: Int, code: Int) {
        val error = assertFailsWith<IllegalArgumentException>("character $code") { hexToBytes(hex) }
        assertEquals(
            "a hex string has only the digits 0-9, a-f and A-F, but the character at index $position is not one of them",
            error.message,
            "character $code",
        )
    }
}
