package dev.eukleis.ciphers

import dev.eukleis.core.equalBytes

/** The number of bytes in a tag, the same in all three ciphers. */
internal const val TAG_SIZE: Int = 16

/**
 * The part of a cipher that differs from the other ciphers: its algorithm, under one key.
 *
 * [Aead] calls the two functions. It checks the sizes first, and hands over arrays that no other
 * thread can change. Only the associated data is the array of the caller, so the functions read it
 * once.
 */
internal interface AeadAlgorithm {
    /** Encrypts [result] in place, all but its last 16 bytes, and writes the tag to these. */
    fun encrypt(result: ByteArray, nonce: ByteArray, associatedData: ByteArray)

    /**
     * Decrypts [text] in place when [tag] is right for it. Returns false for a wrong tag. The
     * bytes of [text] are then the same as before, and not plaintext that nobody authenticated.
     */
    fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean
}

/**
 * Whether [tag], which came with a message, is [expected], the right tag for that message. It
 * overwrites [expected].
 *
 * The right tag for a forged message is a secret. With it and the tag of a real message under the
 * same nonce, an attacker can compute the hash key of AES-GCM, and then forge any message.
 */
internal fun isRightTag(expected: ByteArray, tag: ByteArray): Boolean {
    val isRight = equalBytes(expected, tag)
    expected.fill(0)
    return isRight
}

/** A copy of [key], which the caller cannot change or overwrite. Throws unless it has [size] bytes. */
internal fun copyOfKey(key: ByteArray, size: Int): ByteArray {
    requireKeySize(key, size)
    return key.copyOf()
}

/** Throws an [IllegalArgumentException] unless [key] has [size] bytes. */
internal fun requireKeySize(key: ByteArray, size: Int) {
    require(key.size == size) { "a key has $size bytes, not ${key.size}" }
}
