package dev.eukleis.hashes

import javax.crypto.Mac
import javax.crypto.SecretKey
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** Compares HMAC-SHA256 with the JDK for keys that no published vector file has. */
class HmacSha256JdkCrossCheckTest {
    // HMAC hashes a key of more than 64 bytes first. The vector files have keys of 32 and of 65
    // bytes, and none between them.
    @Test
    fun tagsMatchForEveryKeyLengthFrom0To130Bytes() {
        val bytes = Random(6).nextBytes(130)
        val message = "eukleis test".encodeToByteArray()

        for (size in 0..bytes.size) {
            val key = bytes.copyOf(size)
            val jdk = Mac.getInstance("HmacSHA256").apply { init(RawKey(key)) }
            assertContentEquals(jdk.doFinal(message), hmacSha256(key, message), "a key of $size bytes")
        }
    }

    /** A `SecretKeySpec` that also accepts a key of 0 bytes. */
    private class RawKey(private val key: ByteArray) : SecretKey {
        override fun getAlgorithm(): String = "HmacSHA256"
        override fun getFormat(): String = "RAW"
        override fun getEncoded(): ByteArray = key.copyOf()
    }
}
