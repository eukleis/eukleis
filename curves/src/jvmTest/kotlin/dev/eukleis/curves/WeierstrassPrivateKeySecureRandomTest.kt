package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import java.security.Provider
import java.security.SecureRandomSpi
import java.security.Security
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `generate` with a scripted `SecureRandom`: a new key is the 32 bytes from the secure random
 * source of the platform, and nothing else. A weaker source would also give keys that differ.
 */
class WeierstrassPrivateKeySecureRandomTest {
    /** Writes the next one of [draws]. The JDK creates the generator itself, so the test cannot pass them in. */
    class ScriptedSpi : SecureRandomSpi() {
        override fun engineSetSeed(seed: ByteArray) = Unit

        override fun engineNextBytes(bytes: ByteArray) {
            val draw = draws.removeFirst()
            assertEquals(draw.size, bytes.size, "the size of the request")
            draw.copyInto(bytes)
        }

        override fun engineGenerateSeed(numBytes: Int): ByteArray = ByteArray(numBytes)

        companion object {
            val draws = ArrayDeque<ByteArray>()
        }
    }

    private class ScriptedProvider : Provider("EukleisCurvesTest", "1", "A scripted SecureRandom") {
        init {
            put("SecureRandom.Scripted", ScriptedSpi::class.java.name)
        }
    }

    @Test
    fun `a new key is the bytes of the secure random source`() {
        // The first draw is above n on both curves, so the key is the second one.
        val aboveOrder = ByteArray(32) { -1 }
        val key = ByteArray(32) { (it * 7 + 3).toByte() }
        val provider = ScriptedProvider()

        for (curve in listOf(secp256k1Keys, p256Keys)) {
            ScriptedSpi.draws += listOf(aboveOrder, key)
            assertEquals(1, Security.insertProviderAt(provider, 1))
            val generated = try {
                curve.generatePrivateKey()
            } finally {
                Security.removeProvider(provider.name)
            }

            assertEquals(bytesToHex(key), bytesToHex(generated.toBytes()), curve.name)
            assertEquals(0, ScriptedSpi.draws.size, "draws that are left")
        }
    }
}
