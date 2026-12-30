package dev.eukleis.ciphers

/** The number of bytes in a tag, the same in all three ciphers. */
internal const val TAG_SIZE: Int = 16

/**
 * The part of a cipher that differs from the other ciphers: its algorithm, under one key.
 *
 * [Aead] calls the two functions. It checks the sizes first, and hands over an array for the nonce
 * that nobody else can change.
 */
internal interface AeadAlgorithm {
    /** The number of bytes in a nonce. */
    val nonceSize: Int

    /** The encrypted [plaintext], then the tag. */
    fun encrypt(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray

    /**
     * The decrypted bytes, or null when the tag at the end of [ciphertext] does not match.
     * [ciphertext] has room for a tag. The function reads each byte of it once: with two reads,
     * another thread could change the bytes between the check of the tag and the decryption.
     */
    fun decrypt(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray?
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
