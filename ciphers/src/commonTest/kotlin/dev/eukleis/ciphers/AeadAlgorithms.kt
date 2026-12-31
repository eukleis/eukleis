package dev.eukleis.ciphers

import kotlin.test.assertContentEquals

// The tests of an AeadAlgorithm call it with these, which make the arrays that Aead makes for it.

/** The encrypted [plaintext], then the tag. */
internal fun AeadAlgorithm.encrypted(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray =
    plaintext.copyOf(plaintext.size + TAG_SIZE).also { encrypt(it, nonce, associatedData) }

/**
 * The decrypted bytes, or null when the tag at the end of [ciphertext] is wrong. Fails when the
 * algorithm changes the text in spite of a wrong tag.
 */
internal fun AeadAlgorithm.decrypted(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray? {
    val text = ciphertext.copyOf(ciphertext.size - TAG_SIZE)
    val tag = ciphertext.copyOfRange(text.size, ciphertext.size)
    if (decrypt(text, tag, nonce, associatedData)) return text
    assertContentEquals(ciphertext.copyOf(text.size), text, "the text after a wrong tag")
    return null
}
