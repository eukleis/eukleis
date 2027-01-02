package dev.eukleis.hashes.sha2

import java.security.MessageDigest

/**
 * SHA-256 with the [MessageDigest] of the JDK or of Android.
 *
 * @param digest has not seen a byte yet, or holds the start of the message. No other object uses it.
 */
internal class MessageDigestSha256(private val digest: MessageDigest) : Sha256Algorithm {
    override fun update(data: ByteArray, startIndex: Int, endIndex: Int) {
        digest.update(data, startIndex, endIndex - startIndex)
    }

    override fun digest(): ByteArray {
        val result = digest.digest()
        // The one of the JDK still holds the end of the message and the state. This overwrites both.
        digest.reset()
        return result
    }

    override fun copy(): MessageDigestSha256 = MessageDigestSha256(digest.clone() as MessageDigest)
}
