package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.BYTES

// The two encodings of an ECDSA signature. The compact form is r and then s, 32 bytes each, with
// the highest first. The other one is ASN.1 DER: a sequence (tag 30) of two integers (tag 02).
// A signature is no secret, so branches here depend on it.

internal const val COMPACT_BYTES = 2 * BYTES

private const val SEQUENCE: Byte = 0x30

private const val INTEGER: Byte = 0x02

/** Throws an [IllegalArgumentException] when [compact] is not r and s, each a number from 1 to n-1. */
internal fun WeierstrassCurve<*, *>.requireSignature(compact: ByteArray) {
    require(compact.size == COMPACT_BYTES) { "a signature in compact form has $COMPACT_BYTES bytes, not ${compact.size}" }
    for ((offset, name) in listOf(0 to "r", BYTES to "s")) {
        val number = scalarFromBytes(compact, offset)
        require(number != null && number.isZero() == 0) { outsideTheRange(name) }
    }
}

private fun outsideTheRange(name: String) = "$name of the signature is not a number from 1 to n-1"

/** The signature [compact] in DER. */
internal fun compactToDer(compact: ByteArray): ByteArray {
    val content = integerToDer(compact, 0) + integerToDer(compact, BYTES)
    // At most 70 bytes, so the length has one byte.
    return byteArrayOf(SEQUENCE, content.size.toByte()) + content
}

/** The number in the 32 bytes of [compact] from [offset] as an integer in DER. It is not 0. */
private fun integerToDer(compact: ByteArray, offset: Int): ByteArray {
    var start = offset
    while (compact[start] == 0.toByte()) start++
    val number = compact.copyOfRange(start, offset + BYTES)
    // The highest bit is the sign, so a number that has it set gets a zero byte in front.
    val content = if (number[0] < 0) byteArrayOf(0) + number else number
    return byteArrayOf(INTEGER, content.size.toByte()) + content
}

/**
 * The compact form of the signature that [der] holds. It can hold numbers of n or more, or 0.
 *
 * It throws an [IllegalArgumentException] when [der] is not in DER, which has one encoding for
 * each pair of numbers, or when a number has more than 32 bytes.
 */
internal fun derToCompact(der: ByteArray): ByteArray {
    // A length of 128 or more has more than one byte in DER, and its first byte is negative here.
    // Two numbers of 32 bytes have at most 70 bytes, so no signature needs that form.
    require(der.size >= 2 && der[0] == SEQUENCE && der[1].toInt() == der.size - 2) {
        "the signature is not in DER: it is not one sequence with a length in its shortest form"
    }
    val compact = ByteArray(COMPACT_BYTES)
    val endOfR = readInteger(der, 2, "r", compact, 0)
    val endOfS = readInteger(der, endOfR, "s", compact, BYTES)
    require(endOfS == der.size) { "the signature is not in DER: the sequence holds more than r and s" }
    return compact
}

/**
 * Reads the integer that starts at [start] of [der], and writes its number to the 32 bytes of
 * [compact] from [offset]. Returns the index after the integer.
 *
 * It checks each index before it reads there, because Kotlin/JS does not.
 */
private fun readInteger(der: ByteArray, start: Int, name: String, compact: ByteArray, offset: Int): Int {
    val content = start + 2
    val size = if (content <= der.size && der[start] == INTEGER) der[start + 1].toInt() else 0
    val end = content + size
    require(
        size > 0 && end <= der.size &&
            // A negative number
            der[content] >= 0 &&
            // A zero byte in front is there only when the number would be negative without it.
            (size == 1 || der[content] != 0.toByte() || der[content + 1] < 0),
    ) { "the signature is not in DER: $name is not an integer in its shortest form" }

    val first = if (der[content] == 0.toByte()) content + 1 else content
    require(end - first <= BYTES) { outsideTheRange(name) }
    der.copyInto(compact, offset + BYTES - (end - first), first, end)
    return end
}
