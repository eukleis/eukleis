// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import dev.eukleis.hashes.sha2.BlockwiseSha256
import dev.eukleis.hashes.sha2.Sha256Algorithm
import dev.eukleis.hashes.sha2.hardwareSha256
import dev.eukleis.hashes.sha2.platformSha256
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmSynthetic

/** The SHA-256 digest of [data], which has 32 bytes. */
public fun sha256(data: ByteArray): ByteArray = hardwareSha256?.digest(data) ?: Sha256().update(data).digest()

/**
 * Computes the SHA-256 digest of a message that arrives in parts.
 *
 * ```
 * val digest = Sha256().update(header).update(body).digest()
 * ```
 *
 * The result is the digest that [sha256] gives for the parts joined into one array.
 *
 * One object hashes one message. After [digest], a call of [update], [digest] or [copy] throws an
 * [IllegalStateException]. Two threads must not use one object at the same time.
 *
 * On native targets, the class uses the SHA-256 instructions of the processor when there are some. On
 * the JVM, it calls the SHA-256 of the JDK, which does so too. From Android 11 on, it calls the one of
 * the system when the first part of the message has 1 KiB or more. The results are the same as those
 * of the Kotlin code, which runs everywhere else.
 *
 * [digest] overwrites the bytes of the message that the object holds, and the state that it
 * derived from them, with zeros. The runtime can have left copies of both in memory, and so can the
 * SHA-256 of the JDK or of Android.
 */
public class Sha256() {
    /** Computes the digest. Null before the first byte, because the choice depends on the first part. */
    private var algorithm: Sha256Algorithm? = null
    private var finished = false

    internal constructor(algorithm: Sha256Algorithm?) : this() {
        this.algorithm = algorithm
    }

    // Each function below carries @Throws for the exceptions that the KDoc names. Without the
    // annotation, such an exception ends a Swift program that calls the function.

    /**
     * Adds all of [data] to the message.
     *
     * Returns this object, so that one expression can hold several calls.
     */
    // Not a default of startIndex below: Swift gets no default arguments, and a caller there would
    // have to pass both indices.
    @Throws(IllegalStateException::class)
    public fun update(data: ByteArray): Sha256 = update(data, 0, data.size)

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without [endIndex], it adds all bytes from [startIndex]. [endIndex]
     * is an index. The last argument of `MessageDigest.update` in Java is a number of bytes.
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): Sha256 {
        checkNotFinished()
        // Before the first change to this object, so that a refused call leaves the message as it was.
        checkRange(data, startIndex, endIndex)
        if (startIndex == endIndex) return this
        val algorithm = algorithm ?: platformSha256(endIndex - startIndex) ?: BlockwiseSha256()
        this.algorithm = algorithm
        algorithm.update(data, startIndex, endIndex)
        return this
    }

    /** Ends the message and returns its digest, which has 32 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray {
        checkNotFinished()
        finished = true
        return (algorithm ?: BlockwiseSha256()).digest()
    }

    /**
     * A second object that holds the message so far. Bytes that one of the two objects gets
     * afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): Sha256 {
        checkNotFinished()
        return Sha256(algorithm?.copy())
    }

    private fun checkNotFinished() {
        check(!finished) { "digest() has ended the message of this object" }
    }

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 32

        /** The number of bytes in one block of the message, which HMAC needs to know. */
        // Kotlin compiles an internal constant to a public field. @JvmSynthetic hides it from Java code.
        @JvmSynthetic
        internal const val BLOCK_SIZE: Int = 64
    }
}
