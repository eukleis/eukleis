package dev.eukleis.core

import java.security.Provider
import java.security.ProviderException
import java.security.SecureRandomSpi
import java.security.Security
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/**
 * `randomBytes` on the JVM with a scripted `SecureRandom`. The JDK takes the default `SecureRandom`
 * from the first security provider that has one, so each test puts its own provider first.
 */
class SecureRandomSourceTest {
    class SequenceSpi : SecureRandomSpi() {
        override fun engineSetSeed(seed: ByteArray) = Unit

        override fun engineNextBytes(bytes: ByteArray) {
            for (index in bytes.indices) bytes[index] = (index * 7 + 3).toByte()
        }

        override fun engineGenerateSeed(numBytes: Int): ByteArray = ByteArray(numBytes)
    }

    class FailingSpi : SecureRandomSpi() {
        override fun engineSetSeed(seed: ByteArray) = Unit

        override fun engineNextBytes(bytes: ByteArray): Unit = throw failure

        override fun engineGenerateSeed(numBytes: Int): ByteArray = ByteArray(numBytes)

        companion object {
            /** What `nextBytes` throws. The JDK creates the generator itself, so the test cannot pass it in. */
            var failure: Throwable = ProviderException("no entropy")
        }
    }

    private class ScriptedProvider(source: Class<out SecureRandomSpi>) : Provider("EukleisTest", "1", "A scripted SecureRandom") {
        init {
            put("SecureRandom.Scripted", source.name)
        }
    }

    private fun <T> withDefaultSecureRandom(source: Class<out SecureRandomSpi>, block: () -> T): T {
        // A call before the provider is in place. It must not fix the source of the calls after it.
        assertEquals(1, randomBytes(1).size)
        val provider = ScriptedProvider(source)
        assertEquals(1, Security.insertProviderAt(provider, 1))
        try {
            return block()
        } finally {
            Security.removeProvider(provider.name)
        }
    }

    @Test
    fun `takes its bytes from the default SecureRandom of the JVM`() {
        val bytes = withDefaultSecureRandom(SequenceSpi::class.java) { randomBytes(300) }

        assertContentEquals(ByteArray(300) { (it * 7 + 3).toByte() }, bytes)
    }

    @Test
    fun `reports a failure of SecureRandom as an IllegalStateException with its cause`() {
        // A provider reports a failure with an unchecked exception or with an Error: the JDK throws
        // an InternalError when no provider has a generator, and a provider can throw an
        // AssertionError for a failed self-test.
        val failures = listOf(ProviderException("no entropy"), InternalError("SHA-1 not available"), AssertionError("self-test failed"))
        for (failure in failures) {
            FailingSpi.failure = failure
            val error = withDefaultSecureRandom(FailingSpi::class.java) {
                assertFailsWith<IllegalStateException>("the source throws $failure") { randomBytes(16) }
            }

            assertEquals("java.security.SecureRandom failed", error.message, "the source throws $failure")
            assertSame(failure, error.cause)
        }
    }

    @Test
    fun `lets an error of the JVM itself through`() {
        // The JVM is out of memory. The random source has not failed.
        val failure = OutOfMemoryError("scripted")
        FailingSpi.failure = failure

        val error = withDefaultSecureRandom(FailingSpi::class.java) {
            assertFailsWith<OutOfMemoryError> { randomBytes(16) }
        }

        assertSame(failure, error)
    }
}
