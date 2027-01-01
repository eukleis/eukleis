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
 * val ciphertext = cipher.encrypt(plaintext = message, nonce = nonce, associatedData = header)
 * val decrypted = cipher.decrypt(ciphertext = ciphertext, nonce = nonce, associatedData = header)
 * ```
 *
 * All arguments are byte arrays, so the compiler accepts them in a wrong order. Name them, as
 * above. An array in the place of the nonce is refused unless it has the size of a nonce. A message
 * of that size then becomes the nonce, which the caller sends unencrypted. When the plaintext and
 * the associated data change places, [encrypt] cannot notice it: the result then holds the
 * associated data, and the message is not in it.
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
public abstract class Aead internal constructor(
    /** The sizes that a nonce can have. */
    private val nonceSizes: IntRange,
    /** Internal for a test, which checks that a cipher uses the fastest version on its target. */
    internal val algorithm: AeadAlgorithm,
) {
    /** For a cipher whose nonces all have [nonceSize] bytes. */
    internal constructor(nonceSize: Int, algorithm: AeadAlgorithm) : this(nonceSize..nonceSize, algorithm)

    private val usedNonces = NonceSet()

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
     * The function checks the sizes first, and does not remember the nonce of a call that it
     * refuses for a size. After that the nonce counts as used, also when the call fails later, such
     * as for a lack of memory.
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
     * @param plaintext the message, of at most 2,147,483,631 bytes. The result is one array, and
     * no array can have more than 16 bytes above that. Some platforms allow less: HotSpot, the
     * usual JVM, 2 bytes less.
     * @param nonce the nonce for this message. It has the `NONCE_SIZE` of the cipher, or one of the
     * sizes that the constructor of [Aes256Gcm] got.
     * @param associatedData bytes that the tag covers and the result does not hold. None by
     * default.
     * @throws IllegalArgumentException when [nonce] has a size that the cipher does not take, or
     * when [plaintext] is too long
     * @throws IllegalStateException when this object got [nonce] before
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    public fun encrypt(
        plaintext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray {
        // The only read of the caller's array, which another thread can change during the call.
        // Every step has to work with the same nonce.
        val ownNonce = nonce.copyOf()
        require(ownNonce.size in nonceSizes) { wrongNonceSize(ownNonce.size) }
        require(plaintext.size <= Int.MAX_VALUE - TAG_SIZE) { "a plaintext of ${plaintext.size} bytes leaves no room for the tag" }
        check(usedNonces.add(ownNonce)) { "this object has encrypted a message under this nonce before" }
        // Before the algorithm makes its key stream, because nothing clears the stream when there is
        // no memory for this array.
        val result = plaintext.copyOf(plaintext.size + TAG_SIZE)
        algorithm.encrypt(result, ownNonce, associatedData)
        return result
    }

    /**
     * Decrypts a result of [encrypt]: the encrypted bytes and the tag, as one array.
     *
     * The object does not remember the nonces of this function. A repeated nonce does harm when
     * a message is encrypted, not when it is decrypted.
     *
     * @param nonce the nonce that the sender passed to [encrypt]
     * @param associatedData the bytes that the sender passed to [encrypt]. None by default.
     * @throws InvalidCiphertextException when [nonce] has a size that the cipher does not take,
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
    ): ByteArray {
        // The only read of the caller's array, as in encrypt.
        val ownNonce = nonce.copyOf()
        if (ownNonce.size !in nonceSizes) throw InvalidCiphertextException(wrongNonceSize(ownNonce.size))
        if (ciphertext.size < TAG_SIZE) {
            throw InvalidCiphertextException("the ciphertext has ${ciphertext.size} bytes, and the tag alone has $TAG_SIZE")
        }
        // These two read each byte of the caller's array once. With a second read, another thread
        // could change the bytes between the check of the tag and the decryption.
        val text = ciphertext.copyOf(ciphertext.size - TAG_SIZE)
        val tag = ciphertext.copyOfRange(text.size, ciphertext.size)
        if (!algorithm.decrypt(text, tag, ownNonce, associatedData)) {
            throw InvalidCiphertextException("the tag does not match the key, the nonce, the ciphertext and the associated data")
        }
        return text
    }

    private fun wrongNonceSize(size: Int): String {
        val sizes = when (nonceSizes.last) {
            nonceSizes.first -> "${nonceSizes.first}"
            Int.MAX_VALUE -> "at least ${nonceSizes.first}"
            else -> "${nonceSizes.first} to ${nonceSizes.last}"
        }
        return "a nonce has $sizes bytes, not $size"
    }
}
