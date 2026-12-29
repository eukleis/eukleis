package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import java.security.Provider
import java.security.SecureRandomSpi
import java.security.Security
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `generate` and `signSchnorr` with a scripted `SecureRandom`: a new key, and the auxiliary bytes of
 * a signature, are the 32 bytes from the secure random source of the platform, and nothing else. A
 * weaker source would also give keys and signatures that differ.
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

        for (curve in listOf(secp256k1Keys, p256Keys)) {
            val generated = withDraws(aboveOrder, key) { curve.generatePrivateKey() }
            assertEquals(bytesToHex(key), bytesToHex(generated.toBytes()), curve.name)
        }
    }

    @Test
    fun `the auxiliary bytes of a Schnorr signature are those of the secure random source`() {
        val privateKey = Secp256k1.PrivateKey.fromBytes(privateKeyBytes)
        val auxRand = ByteArray(32) { (it * 5 + 9).toByte() }

        val signature = withDraws(auxRand) { privateKey.signSchnorr(message) }
        assertEquals(bytesToHex(privateKey.signSchnorr(message, auxRand)), bytesToHex(signature))
    }

    /** Calls [block] while the secure random source of the platform gives [draws], and checks that it used them all. */
    private fun <T> withDraws(vararg draws: ByteArray, block: () -> T): T {
        val provider = ScriptedProvider()
        ScriptedSpi.draws += draws
        assertEquals(1, Security.insertProviderAt(provider, 1))
        val result = try {
            block()
        } finally {
            Security.removeProvider(provider.name)
        }
        assertEquals(0, ScriptedSpi.draws.size, "draws that are left")
        return result
    }
}
