// Java code finds the public functions of core on one class, Bytes.
@file:JvmName("Bytes")
@file:JvmMultifileClass

package dev.eukleis.core

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName

/**
 * Writes [bytes] as lowercase hex digits, two for each byte.
 *
 * The running time depends only on the number of bytes, so a secret key is safe to pass.
 */
public fun bytesToHex(bytes: ByteArray): String {
    val digits = CharArray(bytes.size * 2)
    for (index in bytes.indices) {
        val byte = bytes[index].toInt()
        digits[2 * index] = hexDigit((byte ushr 4) and 0xf)
        digits[2 * index + 1] = hexDigit(byte and 0xf)
    }
    val text = digits.concatToString()
    // The bytes can be a secret key.
    digits.fill('0')
    return text
}

/**
 * Reads the hex digits of [hex] as bytes, two digits for each byte. Digits can be of either case.
 *
 * Throws an [IllegalArgumentException] when [hex] has an odd number of characters, or a character
 * that is not a hex digit, such as a space or the `x` of a `0x` prefix. The message gives the
 * position of the character and not the text, which can be a secret.
 *
 * For a valid [hex], the running time depends only on its length.
 */
// A public function that needs no opt-in declares with @Throws every exception that its KDoc
// names. Without the annotation, the exception ends a Swift program that calls the function.
@Throws(IllegalArgumentException::class)
public fun hexToBytes(hex: String): ByteArray {
    require(hex.length % 2 == 0) { "a hex string has two digits for each byte, but this one has ${hex.length} characters" }
    val bytes = ByteArray(hex.length / 2)
    for (index in bytes.indices) {
        val high = hexValue(hex[2 * index])
        val low = hexValue(hex[2 * index + 1])
        // Negative when either is -1. This branch depends on whether the text is valid, not on its digits.
        if ((high or low) < 0) {
            val position = if (high < 0) 2 * index else 2 * index + 1
            // The digits before this one can be the start of a secret key.
            bytes.fill(0)
            throw IllegalArgumentException(
                "a hex string has only the digits 0-9, a-f and A-F, but the character at index $position is not one of them",
            )
        }
        bytes[index] = ((high shl 4) or low).toByte()
    }
    return bytes
}

/** The value of the hex digit [digit], or -1 when it is not one. It uses no branch and no table lookup. */
private fun hexValue(digit: Char): Int {
    // 0 to 9 for '0' to '9'.
    val number = digit.code - 48
    // 10 to 15 for 'a' to 'f' and for 'A' to 'F'. An uppercase letter is its lowercase letter without the bit 32.
    val letter = (digit.code or 32) - 87
    // Each is -1 when its value is in range, and 0 otherwise.
    val isNumber = ((number or (9 - number)) shr 31).inv()
    val isLetter = (((letter - 10) or (15 - letter)) shr 31).inv()
    return (number and isNumber) or (letter and isLetter) or (isNumber or isLetter).inv()
}

/** The digit for [value], which is from 0 to 15. It uses no branch and no table lookup. */
private fun hexDigit(value: Int): Char {
    // -1 when the value is below 10, and 0 otherwise.
    val belowTen = (value - 10) shr 31
    // 'a' is 97, which is 87 + 10. '0' is 48, which is 87 - 39.
    return (87 + value + (belowTen and -39)).toChar()
}
