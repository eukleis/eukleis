package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.withSecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `generate` and `signSchnorr` with a scripted `SecureRandom`: a new key, and the auxiliary bytes of
 * a signature, are the 32 bytes from the secure random source of the platform, and nothing else. A
 * weaker source would also give keys and signatures that differ.
 */
class WeierstrassPrivateKeySecureRandomTest {
    @Test
    fun `a new key is the bytes of the secure random source`() {
        // The first draw is above n on both curves, so the key is the second one.
        val aboveOrder = ByteArray(32) { -1 }
        val key = ByteArray(32) { (it * 7 + 3).toByte() }

        for (curve in listOf(secp256k1Keys, p256Keys)) {
            val generated = withSecureRandom(aboveOrder, key) { curve.generatePrivateKey() }
            assertEquals(bytesToHex(key), bytesToHex(generated.toBytes()), curve.name)
        }
    }

    @Test
    fun `the auxiliary bytes of a Schnorr signature are those of the secure random source`() {
        val privateKey = Secp256k1.PrivateKey.fromBytes(privateKeyBytes)
        val auxRand = ByteArray(32) { (it * 5 + 9).toByte() }

        val signature = withSecureRandom(auxRand) { privateKey.signSchnorr(message) }
        assertEquals(bytesToHex(privateKey.signSchnorr(message, auxRand)), bytesToHex(signature))
    }
}
