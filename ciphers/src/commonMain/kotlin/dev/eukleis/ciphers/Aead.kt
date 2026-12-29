package dev.eukleis.ciphers

import kotlin.jvm.JvmOverloads

/**
 * Authenticated encryption with associated data (AEAD) under one key.
 *
 * Eukleis has three such ciphers: [XChaCha20Poly1305], [ChaCha20Poly1305] and [Aes256Gcm].
 *
 * ```
 * val cipher = XChaCha20Poly1305(key)
 * val nonce = randomBytes(XChaCha20Poly1305.NONCE_SIZE)
 * val ciphertext = cipher.encrypt(plaintext, nonce)
 * val decrypted = cipher.decrypt(ciphertext, nonce)
 * ```
 *
 * Each message needs its own nonce. Two messages under one key and one nonce break the cipher: an
 * attacker learns the XOR of the two plaintexts and can forge messages. The caller makes the
 * nonce: new random bytes for each message, from `randomBytes` of `eukleis-core`, or the value
 * that a protocol fixes, such as a message counter. The nonce is not secret and is not part of
 * the ciphertext. The receiver needs it, so send it along with the ciphertext.
 *
 * The associated data is not encrypted and is not part of the ciphertext. The tag covers it, so
 * decryption fails unless the receiver passes the same bytes.
 *
 * Several threads can use one object at the same time. An object holds its key, which never
 * changes, and the nonces that [encrypt] got.
 */
public abstract class Aead internal constructor() {
    // Each function below carries @Throws for the exceptions that its KDoc names. Without the
    // annotation, such an exception ends a Swift program that calls the function.

    /**
     * Encrypts [plaintext] under [nonce].
     *
     * Returns the encrypted bytes and the tag as one array, which is 16 bytes longer than
     * [plaintext]. The nonce is not part of it. [decrypt] reads it with the same nonce.
     *
     * The object remembers each nonce that it got here, and refuses to encrypt under one a second
     * time, also when the plaintext is the same. When two threads pass one new nonce at the same
     * time, exactly one of the two calls throws.
     *
     * The function checks the size of the nonce first, and does not remember a nonce of the wrong
     * size. A nonce of the right size counts as used from then on, also when the call fails
     * afterwards.
     *
     * This check has three limits:
     *
     * - It covers one object. A second object with the same key knows nothing of the nonces of
     *   this one, and neither does the same program after a restart.
     * - It covers this function only. A nonce that the object got in [decrypt] does not count.
     *   So two parties that share one key must not take the same nonces, as they would when
     *   both count their messages from 0.
     * - The object keeps a copy of each nonce for as long as it lives. Its memory grows with the
     *   number of messages that it encrypts, by the size of a nonce or more for each.
     *
     * @param nonce the nonce for this message, which has the nonce size of the cipher
     * @param associatedData bytes that the tag covers and the result does not hold. None by
     * default.
     * @throws IllegalArgumentException when [nonce] does not have the nonce size of the cipher
     * @throws IllegalStateException when this object got [nonce] before
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun encrypt(
        plaintext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray = TODO()

    /**
     * Decrypts a result of [encrypt]: the encrypted bytes and the tag, as one array.
     *
     * The object does not remember the nonces of this function. A repeated nonce does harm when
     * a message is encrypted, not when it is decrypted.
     *
     * @param nonce the nonce that the sender passed to [encrypt]
     * @param associatedData the bytes that the sender passed to [encrypt]. None by default.
     * @throws InvalidCiphertextException when [nonce] does not have the nonce size of the cipher,
     * when [ciphertext] is too short to hold a tag, or when the tag does not match the key,
     * [nonce], [ciphertext] and [associatedData]. The function then returns no part of the
     * plaintext. A nonce often arrives with the message, so a nonce of the wrong size counts as
     * a message that is not valid, and one `catch` covers all that another party can send.
     */
    @JvmOverloads
    @Throws(InvalidCiphertextException::class)
    public fun decrypt(
        ciphertext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray = TODO()
}
