// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads

/** The SHA-256 digest of [data], which has 32 bytes. */
public fun sha256(data: ByteArray): ByteArray = TODO()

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
 */
public class Sha256 {
    init {
        TODO()
    }

    // Each function below carries @Throws for the exceptions that the KDoc names. Without the
    // annotation, such an exception ends a Swift program that calls the function.

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without the two indices, it adds all of [data]. [endIndex] is an
     * index. The last argument of `MessageDigest.update` in Java is a number of bytes.
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int = 0, endIndex: Int = data.size): Sha256 = TODO()

    /** Ends the message and returns its digest, which has 32 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray = TODO()

    /**
     * A second object that holds the message so far. Bytes that one of the two objects gets
     * afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): Sha256 = TODO()

    public companion object {
        /** The number of bytes in a digest. */
        public const val OUTPUT_SIZE: Int = 32

        /** The number of bytes in one block of the message, which HMAC needs to know. */
        public const val BLOCK_SIZE: Int = 64
    }
}
