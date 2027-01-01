package dev.eukleis.core

import dev.eukleis.testkit.withFailingSecureRandom
import dev.eukleis.testkit.withSecureRandom
import java.security.ProviderException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/** `randomBytes` on the JVM with a scripted `SecureRandom`. */
class SecureRandomSourceTest {
    // A call before the scripted source is in place. It must not fix the source of the calls after it.
    @BeforeTest
    fun callWithTheSourceOfTheJdk() {
        assertEquals(1, randomBytes(1).size)
    }

    @Test
    fun `takes its bytes from the default SecureRandom of the JVM`() {
        val draw = ByteArray(300) { (it * 7 + 3).toByte() }
        val bytes = withSecureRandom(draw) { randomBytes(300) }

        assertContentEquals(draw, bytes)
    }

    @Test
    fun `reports a failure of SecureRandom as an IllegalStateException with its cause`() {
        // A provider reports a failure with an unchecked exception or with an Error: the JDK throws
        // an InternalError when no provider has a generator, and a provider can throw an
        // AssertionError for a failed self-test.
        val failures = listOf(ProviderException("no entropy"), InternalError("SHA-1 not available"), AssertionError("self-test failed"))
        for (failure in failures) {
            val error = withFailingSecureRandom(failure) {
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

        val error = withFailingSecureRandom(failure) {
            assertFailsWith<OutOfMemoryError> { randomBytes(16) }
        }

        assertSame(failure, error)
    }
}
