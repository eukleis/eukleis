package dev.eukleis.core

import java.security.SecureRandom

// Kotlin compiles an internal function to a public method. @JvmSynthetic hides it from Java code.
@JvmSynthetic
@Suppress("TooGenericExceptionCaught", "InstanceOfCheckForException")
internal actual fun fillRandom(bytes: ByteArray) {
    try {
        // A new instance for each call, created inside the try. A failure to create it is then
        // reported like a failure to read, and the next call starts from the JVM's configuration
        // again. Measured on macOS with JDK 21 for 32 bytes: with the default generator a call
        // takes about as long with a new instance as with a shared one, and with the JDK's DRBG a
        // call with a new instance took 1 to 5 microseconds.
        SecureRandom().nextBytes(bytes)
    } catch (e: Throwable) {
        // An Error is a failure of the source too. The JDK throws an InternalError when no provider
        // has a generator, and a provider can throw an AssertionError or a LinkageError. Any other
        // error of the JVM itself, such as an OutOfMemoryError, passes through unchanged.
        if (e is VirtualMachineError && e !is InternalError) throw e
        throw IllegalStateException("java.security.SecureRandom failed", e)
    }
}
