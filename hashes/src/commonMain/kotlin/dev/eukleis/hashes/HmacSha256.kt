// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads

/**
 * The HMAC-SHA256 tag of [message] under [key], which has 32 bytes. RFC 2104 defines HMAC.
 *
 * A key of any length is valid, also an empty one. RFC 2104 advises against a key of fewer than
 * 32 bytes.
 *
 * To check a tag that another party sent, compare it with the result through `equalBytes` of
 * `eukleis-core`. `contentEquals` stops at the first byte that differs, and the time it takes
 * tells an attacker how many bytes of a forged tag are right.
 */
public fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray = TODO()

/**
 * Computes the HMAC-SHA256 tag of a message that arrives in parts.
 *
 * ```
 * val tag = HmacSha256(key).update(header).update(body).digest()
 * ```
 *
 * The result is the tag that [hmacSha256] gives for the parts joined into one array.
 *
 * One object authenticates one message. After [digest], a call of [update], [digest] or [copy]
 * throws an [IllegalStateException]. Two threads must not use one object at the same time.
 *
 * @constructor Starts a message under [key]. The object does not keep [key] itself, so the
 * caller can overwrite the array afterwards.
 */
public class HmacSha256(key: ByteArray) {
    init {
        TODO()
    }

    // Each function below carries @Throws for the exceptions that the KDoc names. Without the
    // annotation, such an exception ends a Swift program that calls the function.

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without the two indices, it adds all of [data]. [endIndex] is an
     * index. The last argument of `Mac.update` in Java is a number of bytes.
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int = 0, endIndex: Int = data.size): HmacSha256 = TODO()

    /** Ends the message and returns its tag, which has 32 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray = TODO()

    /**
     * A second object that holds the key and the message so far. Bytes that one of the two
     * objects gets afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): HmacSha256 = TODO()
}
