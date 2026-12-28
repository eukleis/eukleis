package dev.eukleis.core

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.linux.SYS_getrandom
import platform.posix.EINTR
import platform.posix.ENOSYS
import platform.posix.errno
import platform.posix.syscall

// The C library that Kotlin/Native links against for Linux x64 is older than the getrandom
// function, so this calls the kernel directly.
@OptIn(ExperimentalForeignApi::class)
internal actual fun fillRandom(bytes: ByteArray) {
    // An empty array has no element to take the address of.
    if (bytes.isEmpty()) return
    bytes.usePinned { pinned ->
        // A kernel older than 5.18 delivers at most 32 MiB less one byte for one call. Any kernel
        // can deliver fewer bytes than asked when a signal arrives during a request for more
        // than 256.
        readFully(bytes.size, maxChunk = Int.MAX_VALUE) { offset, length ->
            // The flags are 0, so the call waits until the kernel has seeded its generator.
            val delivered = syscall(SYS_getrandom.toLong(), pinned.addressOf(offset), length.toULong(), 0uL)
            when {
                delivered > 0 -> delivered.toInt()
                // The kernel documents no such result. Asking again could go on for ever.
                delivered == 0L -> error("the getrandom system call delivered no bytes for a request of $length")
                // A signal arrived before the first byte. Ask again.
                errno == EINTR -> 0
                errno == ENOSYS -> error("this kernel has no getrandom system call, which Linux has had since version 3.17")
                else -> error("the getrandom system call failed with the error number $errno")
            }
        }
    }
}
