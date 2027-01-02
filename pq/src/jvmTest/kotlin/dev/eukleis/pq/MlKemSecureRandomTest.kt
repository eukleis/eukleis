package dev.eukleis.pq

import dev.eukleis.core.bytesToHex
import dev.eukleis.pq.mlkem.EncapsulationKey
import dev.eukleis.pq.mlkem.ParameterSet
import dev.eukleis.testkit.withSecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals

/** The functions that take random bytes, with a scripted `SecureRandom`. A weaker source would also give results that differ. */
class MlKemSecureRandomTest {
    @Test
    fun `the seed of a new key is the bytes of the secure random source`() {
        val draw = ByteArray(64) { (it * 7 + 0x27).toByte() }

        for (keys in listOf(mlKem512Keys, mlKem768Keys, mlKem1024Keys)) {
            val privateKey = withSecureRandom(draw) { keys.generate() }
            assertEquals(bytesToHex(draw), bytesToHex(privateKey.toSeed()), keys.name)
        }
    }

    @Test
    fun `encapsulate uses the bytes of the secure random source`() {
        val draw = ByteArray(32) { (it * 7 + 0x27).toByte() }
        val publicKey = mlKem768Keys.privateKey().publicKey

        val encapsulation = withSecureRandom(draw) { publicKey.encapsulate() }

        val expected = EncapsulationKey(ParameterSet.ML_KEM_768, publicKey.toBytes()).encapsulate(draw)
        assertEquals(bytesToHex(expected.sharedSecret), bytesToHex(encapsulation.sharedSecret))
        assertEquals(bytesToHex(expected.ciphertext), bytesToHex(encapsulation.ciphertext))
    }
}
