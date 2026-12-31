package dev.eukleis.ciphers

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
     * Decrypts [text] in place when [tag] is right for it. Returns false for a wrong tag, and leaves
     * [text] as it is, so that no array ever holds plaintext that nobody authenticated.
     */
    fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean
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
