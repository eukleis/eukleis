// Java code finds the functions of hashes on one class, Hashes.
@file:JvmName("Hashes")
@file:JvmMultifileClass

package dev.eukleis.hashes

import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName

/** The most bytes that HKDF-SHA256 returns: the counter of RFC 5869 is one byte and starts at 1. */
private const val MAX_LENGTH = 255 * Sha256.OUTPUT_SIZE

// The three functions have no default arguments. Two of the four arguments of hkdfSha256 are byte
// arrays that a caller can leave out, and a call with one of them missing would not say which.

/**
 * Derives [length] bytes of key material from [ikm] with HKDF-SHA256, which RFC 5869 defines.
 *
 * The result is what [hkdfSha256Expand] returns for the result of [hkdfSha256Extract].
 *
 * @param ikm the input key material, such as the shared secret of a key exchange. HKDF does not
 * make a password hard to guess: a password needs a password hash.
 * @param salt a value that need not be secret, random where the protocol allows it, or null for
 * no salt. RFC 5869 then uses 32 zero bytes.
 * @param info a value that names the use of the result, such as a protocol and a key in it. The
 * results for two values of [info] tell nothing about each other. An empty array is valid.
 * @param length the number of bytes to return, from 0 to 8,160, which is 255 times the 32 bytes
 * of SHA-256.
 * @throws IllegalArgumentException when [length] is outside that range
 */
// @Throws here and on hkdfSha256Expand: without the annotation, the exception ends a Swift
// program that calls the function.
@Throws(IllegalArgumentException::class)
public fun hkdfSha256(ikm: ByteArray, salt: ByteArray?, info: ByteArray, length: Int): ByteArray {
    val prk = hkdfSha256Extract(ikm, salt)
    try {
        return hkdfSha256Expand(prk, info, length)
    } finally {
        prk.fill(0)
    }
}

/**
 * The first step of HKDF-SHA256: a pseudorandom key of 32 bytes from [ikm] and [salt].
 *
 * @param ikm the input key material
 * @param salt a value that need not be secret, or null for no salt. RFC 5869 then uses 32 zero
 * bytes.
 */
public fun hkdfSha256Extract(ikm: ByteArray, salt: ByteArray?): ByteArray =
    hmacSha256(salt ?: ByteArray(Sha256.OUTPUT_SIZE), ikm)

/**
 * The second step of HKDF-SHA256: [length] bytes of key material from the pseudorandom key [prk].
 *
 * @param prk a pseudorandom key of at least 32 bytes, such as the result of [hkdfSha256Extract].
 * The shared secret of a key exchange is not one, although it can have 32 bytes: pass it to
 * [hkdfSha256Extract] or to [hkdfSha256].
 * @param info a value that names the use of the result. An empty array is valid.
 * @param length the number of bytes to return, from 0 to 8,160
 * @throws IllegalArgumentException when [prk] has fewer than 32 bytes, or when [length] is
 * outside that range
 */
@Throws(IllegalArgumentException::class)
public fun hkdfSha256Expand(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
    require(prk.size >= Sha256.OUTPUT_SIZE) { "a pseudorandom key has at least 32 bytes, but this one has ${prk.size}" }
    require(length in 0..MAX_LENGTH) { "HKDF-SHA256 returns from 0 to $MAX_LENGTH bytes, not $length" }

    // Before the hash of the key, because nothing clears that when there is no memory for this array.
    val output = ByteArray(length)
    // Block n of the output is T(n) of RFC 5869: the tag of T(n-1), info and the byte n. T(0) is
    // empty. Each block starts with a copy of this object, which has hashed the key already.
    val keyed = HmacSha256(prk)
    val counter = ByteArray(1)
    var block = ByteArray(0)
    for (start in 0 until length step Sha256.OUTPUT_SIZE) {
        counter[0]++
        val next = keyed.copy().update(block).update(info).update(counter).digest()
        block.fill(0)
        block = next
        block.copyInto(output, start, 0, minOf(block.size, length - start))
    }

    // The last block can hold bytes that are not part of the output. digest clears the state that
    // comes from the key.
    block.fill(0)
    keyed.digest()
    return output
}
