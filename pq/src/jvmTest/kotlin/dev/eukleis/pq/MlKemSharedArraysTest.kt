package dev.eukleis.pq

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.whileAnotherThreadWrites
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Another thread can write to an array of the caller during a call. The tests run on the JVM, where
// they can start a thread that shares the array.
class MlKemSharedArraysTest {
    private val privateKey = mlKem512Keys.privateKey()

    // PublicKey.fromBytes needs the bytes twice, for the check and for the object.
    @Test
    fun aPublicKeyThatChangesDuringTheCallHoldsCheckedBytes() {
        val bytes = privateKey.publicKey.toBytes()
        // The first number becomes 4095.
        val tooLarge = bytes.copyOf().also {
            it[0] = -1
            it[1] = -1
        }
        var accepted = 0
        var refused = 0
        whileAnotherThreadWrites(listOf(bytes, tooLarge)) { shared ->
            repeat(50_000) {
                val publicKey = runCatching { MlKem512.PublicKey.fromBytes(shared) }.getOrNull()
                if (publicKey == null) {
                    refused++
                } else {
                    accepted++
                    // It would throw an exception for bytes that do not pass the check.
                    MlKem512.PublicKey.fromBytes(publicKey.toBytes())
                }
            }
        }
        assertTrue(accepted > 0 && refused > 0, "$accepted keys were accepted and $refused refused")
    }

    // decapsulate needs the ciphertext three times: to decrypt it, to compare it and to hash it. Two
    // ciphertexts that differ in one byte have no third one between them. So every other result
    // comes from a call that mixed the two.
    @Test
    fun aCiphertextThatChangesDuringTheCallIsOneOfTheTwo() {
        val encapsulation = privateKey.publicKey.encapsulate()
        val ciphertext = encapsulation.ciphertext
        val changed = ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        val expected = setOf(bytesToHex(encapsulation.sharedSecret), bytesToHex(privateKey.decapsulate(changed)))

        val results = HashSet<String>()
        whileAnotherThreadWrites(listOf(ciphertext, changed)) { shared ->
            repeat(50_000) { results += bytesToHex(privateKey.decapsulate(shared)) }
        }

        assertEquals(expected, results)
    }
}
