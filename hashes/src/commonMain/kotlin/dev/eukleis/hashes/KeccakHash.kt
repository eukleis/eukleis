package dev.eukleis.hashes

import dev.eukleis.hashes.keccak.Sponge
import kotlin.jvm.JvmOverloads

/**
 * Computes the digest of a message that arrives in parts: what the four sizes of SHA-3 and
 * [Keccak256] share.
 *
 * ```
 * val digest = Sha3_256().update(header).update(body).digest()
 * ```
 *
 * The result is the digest that the function of the same name, such as [sha3_256], gives for the
 * parts joined into one array.
 *
 * One object hashes one message. After [digest], a call of [update], [digest] or [copy] throws an
 * [IllegalStateException]. Two threads must not use one object at the same time.
 *
 * [digest] overwrites the bytes of the message that the object holds, and the state that it
 * derived from them, with zeros. The runtime can have left copies of both in memory. An object
 * that never gets to [digest] keeps both.
 *
 * @param H the class of the object itself, which [update] and [copy] return
 */
public abstract class KeccakHash<H : KeccakHash<H>> internal constructor(
    private val sponge: Sponge,
    private val outputSize: Int,
    private val fromSponge: (Sponge) -> H,
) {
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
    public fun update(data: ByteArray): H = update(data, 0, data.size)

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
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): H {
        sponge.absorb(data, startIndex, endIndex)
        // Each class that extends this one names itself as H.
        @Suppress("UNCHECKED_CAST")
        return this as H
    }

    /** Ends the message and returns its digest. */
    @Throws(IllegalStateException::class)
    public fun digest(): ByteArray {
        val digest = ByteArray(outputSize)
        sponge.squeeze(digest, 0, outputSize)
        sponge.clear()
        return digest
    }

    /**
     * A second object that holds the message so far. Bytes that one of the two objects gets
     * afterwards do not reach the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): H = fromSponge(sponge.copy())
}
