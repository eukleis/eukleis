package dev.eukleis.ciphers

import kotlin.jvm.JvmOverloads

/**
 * Authenticated encryption with associated data (AEAD) under one key.
 *
 * Eukleis has three such ciphers: [XChaCha20Poly1305], [ChaCha20Poly1305] and [Aes256Gcm].
 *
 * ```
 * val cipher = XChaCha20Poly1305(key)
 * val ciphertext = cipher.encrypt(plaintext, associatedData)
 * val decrypted = cipher.decrypt(ciphertext, associatedData)
 * ```
 *
 * The associated data is not encrypted and is not part of the ciphertext. The tag covers it, so
 * decryption fails unless the receiver passes the same bytes.
 *
 * An object holds its key and nothing that changes, so several threads can use one object at the
 * same time.
 */
public abstract class Aead internal constructor() {
    /**
     * Encrypts [plaintext] under a new random nonce.
     *
     * Returns the nonce, the encrypted bytes and the tag as one array, in that order. The array
     * is longer than [plaintext] by the nonce and by the 16 bytes of the tag. [decrypt] reads it.
     *
     * The nonce comes from `randomBytes` of `eukleis-core`, which throws an
     * [IllegalStateException] when the platform has no secure random source.
     *
     * @param associatedData bytes that the tag covers and the result does not hold. None by
     * default.
     */
    @JvmOverloads
    public fun encrypt(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray = TODO()

    /**
     * Decrypts a result of [encrypt]: a nonce, the encrypted bytes and the tag, as one array.
     *
     * @param associatedData the bytes that the sender passed to [encrypt]. None by default.
     * @throws InvalidCiphertextException when [ciphertext] is too short to hold a nonce and a
     * tag, or when the tag does not match the key, [ciphertext] and [associatedData]. The
     * function then returns no part of the plaintext.
     */
    @JvmOverloads
    @Throws(InvalidCiphertextException::class)
    public fun decrypt(ciphertext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray = TODO()

    /**
     * Encrypts [plaintext] under a [nonce] that the caller chooses.
     *
     * Returns the encrypted bytes and the tag as one array, which is 16 bytes longer than
     * [plaintext]. The nonce is not part of it. [decryptWithNonce] reads it.
     *
     * Call it only where a protocol fixes the nonce, such as a message counter. Two messages
     * under one key and one nonce break the cipher: an attacker learns the XOR of the two
     * plaintexts and can forge messages. [encrypt] takes a new random nonce for each message.
     *
     * Kotlin code has to opt in to [ExplicitNonce] to call this function. Java and Swift have no
     * opt-in, so code in those languages can call it without one.
     *
     * @param associatedData bytes that the tag covers and the result does not hold. None by
     * default.
     * @throws IllegalArgumentException when [nonce] does not have the nonce size of the cipher
     */
    @ExplicitNonce
    @JvmOverloads
    public fun encryptWithNonce(
        nonce: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray = TODO()

    /**
     * Decrypts a result of [encryptWithNonce]: the encrypted bytes and the tag, as one array.
     *
     * It needs no opt-in. A repeated nonce does harm when a message is encrypted, not when it is
     * decrypted.
     *
     * @param nonce the nonce that the sender passed to [encryptWithNonce]
     * @param associatedData the bytes that the sender passed to [encryptWithNonce]. None by
     * default.
     * @throws InvalidCiphertextException when [nonce] does not have the nonce size of the cipher,
     * when [ciphertext] is too short to hold a tag, or when the tag does not match the key,
     * [nonce], [ciphertext] and [associatedData]. The function then returns no part of the
     * plaintext. A nonce often arrives with the message, so a nonce of the wrong size counts as
     * a message that is not valid, and one `catch` covers all that another party can send.
     */
    @JvmOverloads
    @Throws(InvalidCiphertextException::class)
    public fun decryptWithNonce(
        nonce: ByteArray,
        ciphertext: ByteArray,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray = TODO()
}
