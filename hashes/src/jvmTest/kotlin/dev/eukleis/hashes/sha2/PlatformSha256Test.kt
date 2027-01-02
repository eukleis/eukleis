@file:OptIn(InternalEukleisApi::class)

package dev.eukleis.hashes.sha2

import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.androidVersion
import dev.eukleis.hashes.Sha256
import dev.eukleis.testkit.HeapDump
import dev.eukleis.testkit.privateField
import java.security.MessageDigest
import java.security.Provider
import java.security.Security
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.conscrypt.Conscrypt
import org.junit.Assume.assumeTrue

// On Android, the SHA-256 of the system. On another JVM, the same one from the library Conscrypt,
// which Google publishes with classes of other names.
private val conscrypt: Provider =
    Security.getProvider("AndroidOpenSSL") ?: Conscrypt.newProviderBuilder().setName("AndroidOpenSSL").build()

/** The SHA-256 of the JDK. On Android, it is the one of the system. */
class JdkSha256Test : FastSha256Test({ MessageDigestSha256(assertNotNull(digestOfPlatform(androidVersion()))) })

class AndroidSha256Test : FastSha256Test({ MessageDigestSha256(MessageDigest.getInstance("SHA-256", conscrypt)) })

class PlatformSha256Test {
    // The Kotlin code gives the same results, only slower. So no test of a result notices which one runs.
    @Test
    fun theFirstPartDecidesWhichCodeRuns() {
        // On the JVM every size, and on Android 1 KiB or more.
        val shortest = if (androidVersion() == null) 1 else 1024

        assertIs<MessageDigestSha256>(algorithmAfter(shortest))
        assertIs<MessageDigestSha256>(algorithmAfter(shortest, 1))
        if (shortest > 1) assertIs<BlockwiseSha256>(algorithmAfter(shortest - 1, shortest))
    }

    @Test
    fun anEmptyPartDecidesNothing() {
        assertNull(privateFieldOrNull(Sha256().update(ByteArray(0))))
    }

    @Test
    fun onlyAndroid11AndLaterUseTheDigestOfTheSystem() {
        Security.addProvider(conscrypt)
        try {
            assertEquals("AndroidOpenSSL", digestOfPlatform(version = 30)?.provider?.name)
            assertEquals("AndroidOpenSSL", digestOfPlatform(version = 37)?.provider?.name)
            assertNull(digestOfPlatform(version = 29))
        } finally {
            if (androidVersion() == null) Security.removeProvider(conscrypt.name)
        }
    }

    @Test
    fun withoutTheProviderThereIsNoDigest() {
        assumeTrue("the system has the provider", androidVersion() == null)
        assertNull(digestOfPlatform(version = 30))
    }

    @Test
    fun theDigestOfTheJdkIsNotTheOneOfAnApplication() {
        assumeTrue("Android has no such digest", androidVersion() == null)
        Security.insertProviderAt(conscrypt, 1)
        try {
            assertEquals("SUN", digestOfPlatform(version = null)?.provider?.name)
        } finally {
            Security.removeProvider(conscrypt.name)
        }
    }

    // The digest of Android calls a shorter message slowly.
    @Test
    fun onlyAndroidNeedsALongFirstPart() {
        assertEquals(1, shortestForPlatform(version = null))
        assertEquals(1024, shortestForPlatform(version = 30))
    }

    @Test
    fun digestLeavesNoCopyOfTheMessageOnTheHeap() {
        // It comes from a class of HotSpot, which Android does not have.
        assumeTrue(androidVersion() == null)

        // One whole block, and 36 bytes that stay in the buffer.
        val heap = HeapDump.after { Sha256().update(ByteArray(100) { 7 }).digest() }

        assertEquals(0, heap.byteArrays(Sha256.BLOCK_SIZE).count { array -> array.count { it == 7.toByte() } >= 36 }, "buffers")
        // The JDK derives 64 words from each block, and the first 16 are the block itself.
        assertEquals(0, heap.intArrays(64).count { array -> array.count { it == 0x07070707 } >= 9 }, "schedules")
    }

    private fun algorithmAfter(vararg sizes: Int): Any {
        val hash = Sha256()
        for (size in sizes) hash.update(ByteArray(size))
        return privateField(hash, "algorithm")
    }

    private fun privateFieldOrNull(hash: Sha256): Any? =
        Sha256::class.java.getDeclaredField("algorithm").apply { isAccessible = true }.get(hash)
}
