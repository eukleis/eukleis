// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import dev.eukleis.hashes.sha2.BlockwiseSha256
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads

/** The ipad of RFC 2104. */
private const val INNER_PAD = 0x36

/** The opad of RFC 2104. */
private const val OUTER_PAD = 0x5c

/**
 * An object for bytes that depend on the key. It never uses the SHA-256 of the JDK or of Android, because
 * either can keep the block with the key in memory.
 */
private fun newHash() = Sha256(BlockwiseSha256())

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
public fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray = HmacSha256(key).update(message).digest()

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
 * An object holds a state that it derives from the key. Whoever reads that state can make tags
 * under the key. [digest] overwrites the state with zeros, but the runtime can have left copies
 * of it in memory. An object that never gets to [digest] keeps its state.
 */
public class HmacSha256 private constructor(
    /** Hashes the key XOR [INNER_PAD], then the message. */
    private val inner: Sha256,
    /** Hashes the key XOR [OUTER_PAD], then the digest of [inner]. */
    private val outer: Sha256,
) {
    /**
     * Starts a message under [key]. The object does not keep [key] itself, so the caller can
     * overwrite the array afterwards.
     */
    public constructor(key: ByteArray) : this(newHash(), newHash()) {
        val block = ByteArray(Sha256.BLOCK_SIZE)
        if (key.size > block.size) {
            val keyDigest = newHash().update(key).digest()
            keyDigest.copyInto(block)
            keyDigest.fill(0)
        } else {
            key.copyInto(block)
        }

        for (index in block.indices) block[index] = (block[index].toInt() xor INNER_PAD).toByte()
        inner.update(block)
        // The first XOR takes INNER_PAD off again.
        for (index in block.indices) block[index] = (block[index].toInt() xor INNER_PAD xor OUTER_PAD).toByte()
        outer.update(block)
        block.fill(0)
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
    public fun update(data: ByteArray): HmacSha256 = update(data, 0, data.size)

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without [endIndex], it adds all bytes from [startIndex]. [endIndex]
     * is an index. The last argument of `Mac.update` in Java is a number of bytes.
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): HmacSha256 {
        inner.update(data, startIndex, endIndex)
        return this
    }

    /** Ends the message and returns its tag, which has 32 bytes. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray {
        val innerDigest = inner.digest()
        outer.update(innerDigest)
        // Whoever has the key and this digest can compute the tag. In hkdfSha256Extract, the key is
        // the salt, which can be public, and the tag is a secret key.
        innerDigest.fill(0)
        return outer.digest()
    }

    /**
     * A second object that holds the key and the message so far. Bytes that one of the two
     * objects gets afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): HmacSha256 = HmacSha256(inner.copy(), outer.copy())
}
