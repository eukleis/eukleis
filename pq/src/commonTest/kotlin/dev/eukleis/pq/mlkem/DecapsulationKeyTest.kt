package dev.eukleis.pq.mlkem

import dev.eukleis.core.bytesToHex
import dev.eukleis.hashes.sha3_256
import dev.eukleis.pq.mlKem1024SeedWycheproof
import dev.eukleis.pq.mlKem512SeedWycheproof
import dev.eukleis.pq.mlKem768SeedWycheproof
import dev.eukleis.pq.mlKemAcvp
import dev.eukleis.pq.mlKemKeyGenerationAcvp
import dev.eukleis.testkit.VectorCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DecapsulationKeyTest {
    /**
     * The encoding of [key] that FIPS 203 calls the decapsulation key and that Eukleis does not
     * have: s, the encapsulation key, its hash, and z.
     */
    private fun expandedKey(key: DecapsulationKey, z: ByteArray): String {
        val s = ByteArray(key.s.size * 3 / 2)
        for (start in key.s.indices step 256) encode(12, s, start * 3 / 2) { key.s[start + it].toInt() }
        return bytesToHex(s + key.encapsulationKey.bytes + sha3_256(key.encapsulationKey.bytes) + z)
    }

    /** The key that the bytes of [expandedKey] hold. */
    private fun fromExpandedKey(parameters: ParameterSet, bytes: ByteArray): DecapsulationKey {
        val sizeOfS = 384 * parameters.k
        val s = ShortArray(256 * parameters.k)
        for (index in 0 until parameters.k) assertTrue(decodeCanonical(bytes, 384 * index, s, 256 * index))
        val encapsulationKey = bytes.copyOfRange(sizeOfS, sizeOfS + parameters.encapsulationKeySize)
        return DecapsulationKey(EncapsulationKey(parameters, encapsulationKey), s, bytes.copyOfRange(bytes.size - 32, bytes.size))
    }

    private fun checkKey(case: VectorCase, seed: ByteArray) {
        val key = generateKey(parametersOf(case), seed)

        assertEquals(case["ek"].lowercase(), bytesToHex(key.encapsulationKey.bytes))
        assertEquals(case["dk"].lowercase(), expandedKey(key, seed.copyOfRange(32, 64)))
    }

    @Test
    fun theKeysOfNistMatch() {
        mlKemKeyGenerationAcvp.forEachCase { case -> checkKey(case, case.bytes("d") + case.bytes("z")) }
    }

    @Test
    fun theKeysOfWycheproofMatch() {
        for (file in listOf(mlKem512SeedWycheproof, mlKem768SeedWycheproof, mlKem1024SeedWycheproof)) {
            file.forEachCase { case -> checkKey(case, case.bytes("seed")) }
        }
    }

    // Half of the ciphertexts are modified. Their result comes from z, and no exception tells.
    @Test
    fun theDecapsulationsOfNistMatch() {
        mlKemAcvp.forEachCase({ it["function"] == "decapsulation" }) { case ->
            val key = fromExpandedKey(parametersOf(case), case.bytes("dk"))

            assertEquals(case["k"].lowercase(), bytesToHex(key.decapsulate(case.bytes("c"))))
        }
    }

    // Each bit of the ciphertext counts. A comparison that misses some of them would accept a
    // ciphertext that the owner of the public key did not make, and that gives the key away.
    @Test
    fun aCiphertextWithOneChangedByteGivesAnotherSecret() {
        val case = mlKemAcvp.cases.first { it["function"] == "encapsulation" }
        val key = fromExpandedKey(parametersOf(case), case.bytes("dk"))
        val ciphertext = case.bytes("c")
        assertEquals(case["k"].lowercase(), bytesToHex(key.decapsulate(ciphertext)))

        val secrets = ciphertext.indices.map { index ->
            val changed = ciphertext.copyOf()
            changed[index] = (changed[index].toInt() xor (1 shl (index % 8))).toByte()
            bytesToHex(key.decapsulate(changed))
        }

        // The secret for a refused ciphertext is a hash of the whole ciphertext.
        assertEquals(ciphertext.size + 1, (secrets + case["k"].lowercase()).toSet().size)
    }
}
