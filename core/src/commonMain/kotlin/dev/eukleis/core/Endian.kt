package dev.eukleis.core

import kotlin.jvm.JvmSynthetic

// Each function checks its range itself and throws an IndexOutOfBoundsException when the bytes do
// not fit. Kotlin/JS does not check array indices: a read past the end gives a wrong number there,
// and a write past the end does nothing.
//
// @JvmSynthetic hides each function from Java code, which has no opt-in to ask for.

/** Reads the four bytes from [offset] as an `Int`, with the first byte as the highest. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.readIntBE(offset: Int): Int {
    checkFits(offset, 4)
    return intBE(offset)
}

/** Reads the four bytes from [offset] as an `Int`, with the first byte as the lowest. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.readIntLE(offset: Int): Int {
    checkFits(offset, 4)
    return intLE(offset)
}

/** Writes [value] to the four bytes from [offset], with the highest byte first. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.writeIntBE(offset: Int, value: Int) {
    checkFits(offset, 4)
    setIntBE(offset, value)
}

/** Writes [value] to the four bytes from [offset], with the lowest byte first. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.writeIntLE(offset: Int, value: Int) {
    checkFits(offset, 4)
    setIntLE(offset, value)
}

/** Reads the eight bytes from [offset] as a `Long`, with the first byte as the highest. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.readLongBE(offset: Int): Long {
    checkFits(offset, 8)
    return (intBE(offset).toLong() shl 32) or (intBE(offset + 4).toLong() and 0xffffffffL)
}

/** Reads the eight bytes from [offset] as a `Long`, with the first byte as the lowest. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.readLongLE(offset: Int): Long {
    checkFits(offset, 8)
    return (intLE(offset).toLong() and 0xffffffffL) or (intLE(offset + 4).toLong() shl 32)
}

/** Writes [value] to the eight bytes from [offset], with the highest byte first. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.writeLongBE(offset: Int, value: Long) {
    checkFits(offset, 8)
    setIntBE(offset, (value ushr 32).toInt())
    setIntBE(offset + 4, value.toInt())
}

/** Writes [value] to the eight bytes from [offset], with the lowest byte first. */
@InternalEukleisApi
@JvmSynthetic
public fun ByteArray.writeLongLE(offset: Int, value: Long) {
    checkFits(offset, 8)
    setIntLE(offset, value.toInt())
    setIntLE(offset + 4, (value ushr 32).toInt())
}

private fun ByteArray.checkFits(offset: Int, length: Int) {
    // `offset + length > size` would overflow for an offset near the largest Int.
    if (offset < 0 || offset > size - length) {
        throw IndexOutOfBoundsException("$length bytes at offset $offset do not fit in an array of $size bytes")
    }
}

private fun ByteArray.intBE(offset: Int): Int =
    (this[offset].toInt() shl 24) or
        ((this[offset + 1].toInt() and 0xff) shl 16) or
        ((this[offset + 2].toInt() and 0xff) shl 8) or
        (this[offset + 3].toInt() and 0xff)

private fun ByteArray.intLE(offset: Int): Int =
    (this[offset].toInt() and 0xff) or
        ((this[offset + 1].toInt() and 0xff) shl 8) or
        ((this[offset + 2].toInt() and 0xff) shl 16) or
        (this[offset + 3].toInt() shl 24)

private fun ByteArray.setIntBE(offset: Int, value: Int) {
    this[offset] = (value ushr 24).toByte()
    this[offset + 1] = (value ushr 16).toByte()
    this[offset + 2] = (value ushr 8).toByte()
    this[offset + 3] = value.toByte()
}

private fun ByteArray.setIntLE(offset: Int, value: Int) {
    this[offset] = value.toByte()
    this[offset + 1] = (value ushr 8).toByte()
    this[offset + 2] = (value ushr 16).toByte()
    this[offset + 3] = (value ushr 24).toByte()
}
