package dev.eukleis.hashes.sha2

/**
 * What a [Sha256][dev.eukleis.hashes.Sha256] object does with the bytes of its message. That class
 * checks the arguments and the order of the calls.
 */
internal interface Sha256Algorithm {
    /** Adds the bytes of [data] from [startIndex] up to [endIndex] to the message. */
    fun update(data: ByteArray, startIndex: Int, endIndex: Int)

    /** Ends the message, returns its digest, and clears this object. */
    fun digest(): ByteArray

    /** A second object that holds the message so far. */
    fun copy(): Sha256Algorithm
}

/**
 * SHA-256 from the platform for a message whose first part has [firstBytes] bytes. Null when
 * [BlockwiseSha256] is the better choice.
 *
 * - The JVM has the SHA-256 of the JDK. HotSpot uses the instructions of the processor for it, and for
 *   no other code.
 * - From Android 11 on, the one of the system uses them too. A call takes longer there, so this is
 *   null for a short part.
 * - Kotlin/Native always gets null. [hardwareSha256] has the instructions there.
 * - JS and Wasm always get null. Browsers have SHA-256 in `crypto.subtle`, which returns a promise,
 *   and `digest` returns bytes.
 */
internal expect fun platformSha256(firstBytes: Int): Sha256Algorithm?

/**
 * The SHA-256 instructions of the processor, which Kotlin/Native reaches through C. Null on a
 * processor without them, and on every other target.
 */
internal expect val hardwareSha256: HardwareSha256?

internal interface HardwareSha256 {
    /** Adds [blocks] blocks of [data] to the 8 words of [state]. The first block starts at [offset]. */
    fun compress(state: IntArray, data: ByteArray, offset: Int, blocks: Int)

    /** The digest of all of [data]. One call of C takes less time than the calls of [compress] for it. */
    fun digest(data: ByteArray): ByteArray
}
