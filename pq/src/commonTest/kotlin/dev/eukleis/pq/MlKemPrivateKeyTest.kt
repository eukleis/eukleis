package dev.eukleis.pq

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The tests of the private keys, which every parameter set shares. A class for each one extends this one. */
internal abstract class MlKemPrivateKeyTest<K : MlKemPublicKey>(private val keys: MlKemKeys<K>) {
    // The file also has ciphertexts that were changed or that nobody made with the public key. Their
    // shared secrets come from the last 32 bytes of the seed.
    @Test
    fun theDecapsulationsOfWycheproofMatch() {
        keys.vectors.forEachCase({ it["result"] == "valid" }) { case ->
            val privateKey = keys.fromSeed(case.bytes("seed"))

            assertEquals(case["ek"], bytesToHex(privateKey.publicKey.toBytes()))
            assertEquals(case["K"], bytesToHex(privateKey.decapsulate(case.bytes("c"))))
        }
    }

    @Test
    fun theSeedsAndCiphertextsThatWycheproofRefusesAreRefused() {
        keys.vectors.forEachCase({ it["result"] == "invalid" }) { case ->
            val seed = case.bytes("seed")
            val ciphertext = case.bytes("c")
            val failure = assertFailsWith<IllegalArgumentException> { keys.fromSeed(seed).decapsulate(ciphertext) }

            val expected = if (seed.size == 64) {
                "a ciphertext of ${keys.name} has ${keys.ciphertextSize} bytes, not ${ciphertext.size}"
            } else {
                "a seed of ${keys.name} has 64 bytes, not ${seed.size}"
            }
            assertEquals(expected, failure.message)
        }
    }

    // The messages are exact, so that none of them can hold bytes of a seed.
    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 32, 63, 65, 96)) {
            val failure = assertFailsWith<IllegalArgumentException> { keys.fromSeed(ByteArray(size) { 1 }) }
            assertEquals("a seed of ${keys.name} has 64 bytes, not $size", failure.message)
        }
        for (size in listOf(0, 1, keys.ciphertextSize - 1, keys.ciphertextSize + 1)) {
            val failure = assertFailsWith<IllegalArgumentException> { keys.privateKey().decapsulate(ByteArray(size)) }
            assertEquals("a ciphertext of ${keys.name} has ${keys.ciphertextSize} bytes, not $size", failure.message)
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val seed = ByteArray(64) { it.toByte() }
        val privateKey = keys.fromSeed(seed)
        seed.fill(2)
        privateKey.toSeed().fill(3)

        assertEquals(bytesToHex(ByteArray(64) { it.toByte() }), bytesToHex(privateKey.toSeed()))
        assertEquals(keys.privateKey().publicKey, privateKey.publicKey)
    }

    // The functions overwrite copies of the key and of the message.
    @Test
    fun aKeyIsTheSameAfterItsUse() {
        val privateKey = keys.privateKey()
        val encapsulation = privateKey.publicKey.encapsulate()
        val ciphertext = bytesToHex(encapsulation.ciphertext)
        val results = List(3) { bytesToHex(privateKey.decapsulate(encapsulation.ciphertext)) }

        assertEquals(List(3) { bytesToHex(encapsulation.sharedSecret) }, results)
        assertEquals(ciphertext, bytesToHex(encapsulation.ciphertext))
        assertEquals(bytesToHex(ByteArray(64) { it.toByte() }), bytesToHex(privateKey.toSeed()))
    }

    @Test
    fun newKeysDiffer() {
        val seeds = List(4) { bytesToHex(keys.generate().toSeed()) }

        assertEquals(List(4) { 128 }, seeds.map { it.length })
        // both halves of the seeds
        assertEquals(8, seeds.flatMap { it.chunked(64) }.toSet().size)
    }

    @Test
    fun onlyTheOwnerOfTheKeyGetsTheSecret() {
        val privateKey = keys.generate()
        val encapsulation = keys.publicKeyFromBytes(privateKey.publicKey.toBytes()).encapsulate()
        val sharedSecret = bytesToHex(encapsulation.sharedSecret)

        assertEquals(64, sharedSecret.length)
        assertEquals(sharedSecret, bytesToHex(privateKey.decapsulate(encapsulation.ciphertext)))
        assertNotEquals(sharedSecret, bytesToHex(keys.generate().decapsulate(encapsulation.ciphertext)))
    }

    @Test
    fun theTextOfAKeyHoldsOnlyTheParameterSet() {
        assertEquals("${keys.name} private key", keys.privateKey().toString())
    }
}

internal class MlKem512PrivateKeyTest : MlKemPrivateKeyTest<MlKem512.PublicKey>(mlKem512Keys)

internal class MlKem768PrivateKeyTest : MlKemPrivateKeyTest<MlKem768.PublicKey>(mlKem768Keys)

internal class MlKem1024PrivateKeyTest : MlKemPrivateKeyTest<MlKem1024.PublicKey>(mlKem1024Keys)
