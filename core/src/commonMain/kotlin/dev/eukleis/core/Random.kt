// Java code finds the public functions of core on one class, Bytes.
@file:JvmName("Bytes")
@file:JvmMultifileClass

package dev.eukleis.core

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmSynthetic

/**
 * Returns [size] bytes from the secure random source of the platform:
 *
 * - `java.security.SecureRandom` on the JVM and on Android
 * - `SecRandomCopyBytes` on iOS and macOS
 * - the `getrandom` system call on Linux
 * - `crypto.getRandomValues` in JavaScript and Wasm, in a browser or in Node.js
 *
 * Throws an [IllegalStateException] when the platform does not have this source, or when the
 * source fails. Eukleis puts no other source in its place. Throws an [IllegalArgumentException]
 * when [size] is negative.
 *
 * On the JVM, `SecureRandom` picks the generator from the security configuration of the JVM, and
 * the JDK has two fallbacks of its own that this function cannot see. With no provider that has a
 * generator, the JDK uses its built-in SHA1PRNG. When it cannot read the configured entropy
 * source, it seeds from thread timing.
 */
@JvmOverloads
@Throws(IllegalArgumentException::class, IllegalStateException::class)
public fun randomBytes(size: Int = 32): ByteArray {
    require(size >= 0) { "the number of random bytes is $size, which is negative" }
    val bytes = ByteArray(size)
    fillRandom(bytes)
    return bytes
}

/**
 * Fills [bytes] from the secure random source of the platform, or throws an
 * [IllegalStateException].
 */
internal expect fun fillRandom(bytes: ByteArray)

/**
 * Calls [read] until it has delivered [size] bytes in all.
 *
 * Each call asks for at most [maxChunk] bytes, from the offset where the call before it stopped.
 * [read] returns the number of bytes it delivered. That number can be lower than the request, and
 * it is 0 when the source was interrupted and the request has to be made again.
 */
// Kotlin compiles an internal function to a public method. @JvmSynthetic hides it from Java code.
@JvmSynthetic
internal inline fun readFully(size: Int, maxChunk: Int, read: (offset: Int, length: Int) -> Int) {
    var offset = 0
    while (offset < size) {
        val length = minOf(maxChunk, size - offset)
        val delivered = read(offset, length)
        check(delivered in 0..length) { "the random source reports $delivered bytes for a request of $length" }
        offset += delivered
    }
}
