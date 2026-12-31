package dev.eukleis.hashes

import kotlin.jvm.JvmSynthetic

/**
 * Throws an [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [bytes].
 *
 * The code that reads or writes the bytes relies on this check. Kotlin/JS does not check array
 * indices, so a read or a write past the end would go unnoticed there.
 */
// Kotlin compiles an internal function to a public one. @JvmSynthetic hides it from Java code.
@JvmSynthetic
internal fun checkRange(bytes: ByteArray, startIndex: Int, endIndex: Int) {
    if (startIndex < 0 || startIndex > endIndex || endIndex > bytes.size) {
        throw IndexOutOfBoundsException("no bytes from $startIndex to $endIndex in an array of ${bytes.size} bytes")
    }
}
