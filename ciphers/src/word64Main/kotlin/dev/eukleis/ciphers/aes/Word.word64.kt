@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readLongBE
import dev.eukleis.core.writeLongBE

internal actual typealias Word = Long

internal actual typealias Words = LongArray

internal actual const val wordSize: Int = 64

internal actual fun repeated(byte: Int): Long = byte * 0x0101010101010101

internal actual fun reverseBytes(word: Long): Long {
    val pairs = ((word and 0x00ff00ff00ff00ff) shl 8) or ((word ushr 8) and 0x00ff00ff00ff00ff)
    val halves = ((pairs and 0x0000ffff0000ffff) shl 16) or ((pairs ushr 16) and 0x0000ffff0000ffff)
    return halves.rotateLeft(32)
}

internal actual fun ByteArray.readWordBE(offset: Int): Long = readLongBE(offset)

internal actual fun ByteArray.writeWordBE(offset: Int, word: Long) {
    writeLongBE(offset, word)
}
