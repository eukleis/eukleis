@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.ciphers.aes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.readIntBE
import dev.eukleis.core.writeIntBE

internal actual typealias Word = Int

internal actual typealias Words = IntArray

internal actual const val wordSize: Int = 32

internal actual fun repeated(byte: Int): Int = byte * 0x01010101

internal actual fun reverseBytes(word: Int): Int =
    ((word and 0x00ff00ff) shl 8 or ((word ushr 8) and 0x00ff00ff)).rotateLeft(16)

internal actual fun ByteArray.readWordBE(offset: Int): Int = readIntBE(offset)

internal actual fun ByteArray.writeWordBE(offset: Int, word: Int) {
    writeIntBE(offset, word)
}
