package dev.eukleis.hashes

import dev.eukleis.hashes.sha2.BlockwiseSha256
import java.security.MessageDigest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

/**
 * Compares the Kotlin code with the JDK for messages that no published vector file has. On the JVM,
 * [Sha256] itself calls the JDK.
 */
class Sha256JdkCrossCheckTest {
    private val jdk = MessageDigest.getInstance("SHA-256")

    @Test
    fun digestsMatchForEveryLengthUpToFiveBlocks() {
        val bytes = Random(6).nextBytes(5 * Sha256.BLOCK_SIZE)

        for (size in 0..bytes.size) {
            val message = bytes.copyOf(size)
            assertContentEquals(jdk.digest(message), Sha256(BlockwiseSha256()).update(message).digest(), "$size bytes")
        }
    }

    // The number of bytes does not fit in an Int from 2 GiB on.
    @Test
    fun digestsMatchForAMessageOfMoreThan2GiB() {
        val mebibyte = Random(6).nextBytes(1 shl 20)
        val hash = Sha256(BlockwiseSha256())

        repeat(2_049) {
            hash.update(mebibyte)
            jdk.update(mebibyte)
        }

        assertContentEquals(jdk.digest(), hash.digest())
    }
}
