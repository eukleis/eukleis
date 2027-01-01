package dev.eukleis.ciphers.aes

import dev.eukleis.ciphers.AeadAlgorithm
import dev.eukleis.ciphers.Aes256Gcm
import dev.eukleis.ciphers.TAG_SIZE
import java.security.Provider
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * GCM with the cipher of Android, which uses the AES instructions of the processor when there are
 * some. It uses [AesGcm], the Kotlin code, where that cipher is no gain.
 *
 * An object keeps the key, and nothing of a message. So several threads can use it at the same time.
 *
 * @param key 32 bytes. The object does not keep the array.
 * @param provider the part of Android that has the cipher
 * @param sizes the sizes of a text for which the object calls the cipher of Android
 * @param isBuffered whether that cipher first copies each message to an array of its own
 */
internal class AndroidAesGcm(
    key: ByteArray,
    private val provider: Provider,
    internal val sizes: IntRange,
    internal val isBuffered: Boolean,
) : AeadAlgorithm {
    private val key = Key(key.copyOf())
    private val kotlin by lazy { AesGcm(this.key.bytes) }

    override fun encrypt(result: ByteArray, nonce: ByteArray, associatedData: ByteArray) {
        val size = result.size - TAG_SIZE
        if (isForKotlin(size, nonce)) return kotlin.encrypt(result, nonce, associatedData)
        val cipher = orNull { cipher(Cipher.ENCRYPT_MODE, nonce, associatedData) }
            ?: return kotlin.encrypt(result, nonce, associatedData)
        // When the memory runs out in doFinal, the message can be encrypted already. So do not encrypt it
        // again with the Kotlin code, which would give the plaintext.
        if (isBuffered) {
            // A second copy would only take time.
            cipher.doFinal(result, 0, size, result, 0)
            return
        }
        val message = orNull { result.copyOf(size) } ?: return kotlin.encrypt(result, nonce, associatedData)
        try {
            cipher.doFinal(message, 0, size, result, 0)
        } finally {
            message.fill(0)
        }
    }

    override fun decrypt(text: ByteArray, tag: ByteArray, nonce: ByteArray, associatedData: ByteArray): Boolean {
        if (isForKotlin(text.size, nonce)) return kotlin.decrypt(text, tag, nonce, associatedData)
        val cipher = orNull { cipher(Cipher.DECRYPT_MODE, nonce, associatedData) }
            ?: return kotlin.decrypt(text, tag, nonce, associatedData)
        // The cipher wants the tag after the text.
        val message = orNull { text + tag } ?: return kotlin.decrypt(text, tag, nonce, associatedData)
        return try {
            cipher.doFinal(message, 0, message.size, text, 0)
            true
        } catch (_: AEADBadTagException) {
            // The cipher decrypts before it compares the tag, and has written to the text.
            message.copyInto(text, endIndex = text.size)
            false
        }
    }

    /** The cipher of Android also refuses nonces that do not have 12 bytes. */
    private fun isForKotlin(size: Int, nonce: ByteArray): Boolean = size !in sizes || nonce.size != Aes256Gcm.NONCE_SIZE

    /**
     * A cipher for one message, which has a copy of [associatedData]. Give its `doFinal` two arrays,
     * unless it [isBuffered]. For a single one, newer versions of Android make a copy of the message,
     * which nothing clears.
     */
    private fun cipher(mode: Int, nonce: ByteArray, associatedData: ByteArray): Cipher {
        // Not kept for the next message. Up to Android 15, a Cipher can hold on to the last one.
        val cipher = Cipher.getInstance("AES/GCM/NoPadding", provider)
        cipher.init(mode, key, GCMParameterSpec(8 * TAG_SIZE, nonce))
        cipher.updateAAD(associatedData)
        return cipher
    }

    /**
     * The key for Android. Each message asks for its bytes, and the key of the JDK, `SecretKeySpec`,
     * makes a copy each time. Android only reads them.
     */
    private class Key(val bytes: ByteArray) : SecretKey {
        override fun getAlgorithm(): String = "AES"
        override fun getFormat(): String = "RAW"
        override fun getEncoded(): ByteArray = bytes
    }
}

/**
 * The result of [make], or null when there is no memory for it. The Kotlin code needs no copy of a
 * message or of its associated data, so it can still do the work.
 */
private inline fun <T> orNull(make: () -> T): T? = try {
    make()
} catch (_: OutOfMemoryError) {
    null
}
