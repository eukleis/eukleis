package dev.eukleis.testkit

import java.security.Provider
import java.security.SecureRandomSpi
import java.security.Security

// The JDK takes the default SecureRandom from the first security provider that has one. So these
// functions put a provider of their own first, for all threads of the JVM, until the block ends.

/**
 * Calls [block] while the default `SecureRandom` of the JVM gives [draws], one for each request.
 *
 * It fails when a request has another size than its draw, when there are more requests than draws,
 * and when [block] leaves a draw.
 */
public fun <T> withSecureRandom(vararg draws: ByteArray, block: () -> T): T {
    val left = ArrayDeque(draws.asList())
    val result = withRandomSource(block) { bytes ->
        val draw = checkNotNull(left.removeFirstOrNull()) { "a request for ${bytes.size} random bytes after the last draw" }
        check(draw.size == bytes.size) { "a request for ${bytes.size} random bytes, and the draw has ${draw.size}" }
        draw.copyInto(bytes)
    }
    check(left.isEmpty()) { "${left.size} of ${draws.size} draws are left" }
    return result
}

/** Calls [block] while each request to the default `SecureRandom` of the JVM throws [failure]. */
public fun <T> withFailingSecureRandom(failure: Throwable, block: () -> T): T = withRandomSource(block) { throw failure }

private fun <T> withRandomSource(block: () -> T, nextBytes: (bytes: ByteArray) -> Unit): T {
    val provider = ScriptedProvider(ScriptedSource(nextBytes))
    check(Security.insertProviderAt(provider, 1) == 1) { "the scripted SecureRandom is not the first one" }
    try {
        return block()
    } finally {
        Security.removeProvider(provider.name)
    }
}

private class ScriptedSource(private val nextBytes: (bytes: ByteArray) -> Unit) : SecureRandomSpi() {
    override fun engineSetSeed(seed: ByteArray) = Unit

    override fun engineNextBytes(bytes: ByteArray) = nextBytes(bytes)

    override fun engineGenerateSeed(numBytes: Int): ByteArray = ByteArray(numBytes)
}

private class ScriptedProvider(source: ScriptedSource) : Provider("EukleisTest", "1", "A scripted SecureRandom") {
    init {
        // The JDK creates the object of a SecureRandom itself. This service gives it ours.
        putService(
            object : Service(this, "SecureRandom", "Scripted", ScriptedSource::class.java.name, null, null) {
                override fun newInstance(constructorParameter: Any?): Any = source
            },
        )
    }
}
