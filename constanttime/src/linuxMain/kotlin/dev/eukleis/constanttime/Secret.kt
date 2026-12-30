@file:OptIn(ExperimentalForeignApi::class)

package dev.eukleis.constanttime

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.get
import kotlinx.cinterop.invoke
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.posix.dlsym
import platform.posix.size_t

// The program looks both functions up while it runs, so that the compiler does not know them. It
// drops the reads of memory from a malloc that it knows, because nobody has written to it. And it
// drops a computation whose result nobody uses.
private val malloc = dlsym(null, "malloc")!!.reinterpret<CFunction<(size_t) -> CPointer<ByteVar>>>()
private val memcpy = dlsym(null, "memcpy")!!
    .reinterpret<CFunction<(CPointer<ByteVar>, CPointer<ByteVar>, size_t) -> Unit>>()

/**
 * A copy of [bytes] that Valgrind takes for uninitialised. It then reports each branch and each
 * memory address that depends on these bytes.
 *
 * The program has to run with the option `--malloc-fill=0`. The new memory then holds zeros, which
 * do not change [bytes].
 */
internal fun secret(bytes: ByteArray): ByteArray {
    val uninitialised = malloc(bytes.size.toULong())
    return ByteArray(bytes.size) { (bytes[it].toInt() xor uninitialised[it].toInt()).toByte() }
}

/**
 * The same for the 32 bytes of a private key or a nonce, except for one bit that is always 0.
 *
 * With this bit, Valgrind sees that the number is below n. That is no secret, but the compiler can
 * choose between the number and null with it, and Valgrind then reports each use of the number.
 *
 * The bit is the highest one of the second byte, because n starts with the bytes ff ff on both
 * curves. The first byte is a secret as a whole. So Valgrind reports a loop over the bytes that
 * stops early, such as one that looks for a byte other than 0, or one that compares with n.
 */
internal fun secretNumber(bytes: ByteArray): ByteArray {
    val number = secret(bytes)
    number[1] = (number[1].toInt() and 0x7f).toByte()
    return number
}

/** Uses [bytes], without a branch that depends on them. */
internal fun use(bytes: ByteArray) {
    bytes.usePinned { memcpy(malloc(bytes.size.toULong()), it.addressOf(0), bytes.size.toULong()) }
}
