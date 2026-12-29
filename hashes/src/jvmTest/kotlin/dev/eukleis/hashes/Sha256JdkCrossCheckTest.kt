package dev.eukleis.hashes

import java.security.MessageDigest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** Compares SHA-256 with the JDK for messages that no published vector file has. */
class Sha256JdkCrossCheckTest {
    private val jdk = MessageDigest.getInstance("SHA-256")

    @Test
    fun digestsMatchForEveryLengthUpToFiveBlocks() {
        val bytes = Random(6).nextBytes(5 * Sha256.BLOCK_SIZE)

        for (size in 0..bytes.size) {
            val message = bytes.copyOf(size)
            assertContentEquals(jdk.digest(message), sha256(message), "$size bytes")
        }
    }

    // The number of bytes does not fit in an Int from 2 GiB on.
    @Test
    fun digestsMatchForAMessageOfMoreThan2GiB() {
        val mebibyte = Random(6).nextBytes(1 shl 20)
        val hash = Sha256()

        repeat(2_049) {
            hash.update(mebibyte)
            jdk.update(mebibyte)
        }

        assertContentEquals(jdk.digest(), hash.digest())
    }
}
