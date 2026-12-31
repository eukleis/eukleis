// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.hashes.keccak.Sponge
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmSynthetic
import kotlin.native.HiddenFromObjC

/** The bits 1111 of section 6.2 of FIPS 202, which end the message, and the first bit of the padding. */
private const val SHAKE_PADDING = 0x1f

/**
 * The first [length] bytes of the output of SHAKE128 for [data].
 *
 * A shorter output is the start of a longer one. Two outputs of different lengths are not
 * independent.
 *
 * @throws IllegalArgumentException when [length] is negative
 */
@Throws(IllegalArgumentException::class)
public fun shake128(data: ByteArray, length: Int): ByteArray = outputOf(newSponge(SHAKE128_BLOCK_SIZE), data, length)

/**
 * The first [length] bytes of the output of SHAKE256 for [data].
 *
 * A shorter output is the start of a longer one. Two outputs of different lengths are not
 * independent.
 *
 * @throws IllegalArgumentException when [length] is negative
 */
@Throws(IllegalArgumentException::class)
public fun shake256(data: ByteArray, length: Int): ByteArray = outputOf(newSponge(SHAKE256_BLOCK_SIZE), data, length)

/**
 * Computes output of any length from a message that arrives in parts: what [Shake128] and
 * [Shake256] share.
 *
 * ```
 * val shake = Shake256().update(header).update(body)
 * val first = shake.squeeze(32)
 * val second = shake.digest(32) // the 32 bytes after them
 * ```
 *
 * All outputs of one object, joined into one array, are the output that [shake128] or [shake256]
 * gives for the whole message.
 *
 * One object takes one message. The first call of [squeeze] ends the message, and a call of
 * [update] then throws an [IllegalStateException]. After [digest], every call throws one. Two
 * threads must not use one object at the same time.
 *
 * [digest] overwrites the bytes of the message and of the output that the object holds, and its
 * state, with zeros. The runtime can have left copies of them in memory. An object that never gets
 * to [digest] keeps them.
 *
 * @param S the class of the object itself, which [update] and [copy] return
 */
public abstract class Shake<S : Shake<S>> internal constructor(
    private val sponge: Sponge,
    private val fromSponge: (Sponge) -> S,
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
    public fun update(data: ByteArray): S = update(data, 0, data.size)

    /**
     * Adds bytes of [data] to the message: the bytes from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. Without [endIndex], it adds all bytes from [startIndex].
     *
     * Returns this object, so that one expression can hold several calls. Throws an
     * [IndexOutOfBoundsException] unless 0 ≤ [startIndex] ≤ [endIndex] ≤ the size of [data].
     */
    @JvmOverloads
    @Throws(IndexOutOfBoundsException::class, IllegalStateException::class)
    public fun update(data: ByteArray, startIndex: Int, endIndex: Int = data.size): S {
        sponge.absorb(data, startIndex, endIndex)
        // Each class that extends this one names itself as S.
        @Suppress("UNCHECKED_CAST")
        return this as S
    }

    /**
     * The next [length] bytes of the output. The first call ends the message.
     *
     * Read the last bytes with [digest], which overwrites the state.
     *
     * @throws IllegalArgumentException when [length] is negative
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun squeeze(length: Int): ByteArray {
        val output = newOutput(length)
        sponge.squeeze(output, 0, length)
        return output
    }

    /**
     * Writes the next bytes of the output to [output], from [startIndex] up to [endIndex], without
     * the byte at [endIndex]. In every other way it is [squeeze].
     *
     * Whole blocks, 168 bytes for SHAKE128 and 136 for SHAKE256, go to [output] without a copy.
     */
    @InternalEukleisApi
    @JvmSynthetic
    // Swift has no opt-in to ask for, and an exception from here would end the program.
    @OptIn(ExperimentalObjCRefinement::class)
    @HiddenFromObjC
    public fun squeezeInto(output: ByteArray, startIndex: Int, endIndex: Int) {
        sponge.squeeze(output, startIndex, endIndex)
    }

    /**
     * The next [length] bytes of the output, as the last call of this object. Without a call of
     * [squeeze] before it, they are the first ones.
     *
     * @throws IllegalArgumentException when [length] is negative
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun digest(length: Int): ByteArray {
        val output = squeeze(length)
        sponge.clear()
        return output
    }

    /**
     * A second object with the message so far, or at the same place of the output. Later calls of
     * one of the two objects do not change the other.
     */
    @Throws(IllegalStateException::class)
    public fun copy(): S = fromSponge(sponge.copy())
}

private const val SHAKE128_BLOCK_SIZE = 168
private const val SHAKE256_BLOCK_SIZE = 136

private fun newSponge(blockSize: Int) = Sponge(blockSize, SHAKE_PADDING)

private fun newOutput(length: Int): ByteArray {
    require(length >= 0) { "SHAKE cannot return $length bytes" }
    return ByteArray(length)
}

private fun outputOf(sponge: Sponge, data: ByteArray, length: Int): ByteArray {
    // Before the message, because nothing clears the sponge when this throws an exception.
    val output = newOutput(length)
    sponge.absorb(data, 0, data.size)
    sponge.squeeze(output, 0, length)
    sponge.clear()
    return output
}

/**
 * SHAKE128 for a message that arrives in parts. [Shake] has its functions.
 *
 * It is made for a security strength of 128 bits. Against collisions, that takes an output of 32
 * bytes, and a longer one does not raise it.
 */
public class Shake128 private constructor(sponge: Sponge) : Shake<Shake128>(sponge, ::Shake128) {
    public constructor() : this(newSponge(SHAKE128_BLOCK_SIZE))
}

/**
 * SHAKE256 for a message that arrives in parts. [Shake] has its functions.
 *
 * It is made for a security strength of 256 bits. Against collisions, that takes an output of 64
 * bytes, and a longer one does not raise it.
 */
public class Shake256 private constructor(sponge: Sponge) : Shake<Shake256>(sponge, ::Shake256) {
    public constructor() : this(newSponge(SHAKE256_BLOCK_SIZE))
}
