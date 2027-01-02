package dev.eukleis.pq

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The tests of the public keys, which every parameter set shares. A class for each one extends this one. */
internal abstract class MlKemPublicKeyTest<K : MlKemPublicKey>(private val keys: MlKemKeys<K>) {
    private val bytes = keys.privateKey().publicKey.toBytes()

    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 32, keys.publicKeySize - 1, keys.publicKeySize + 1)) {
            val failure = assertFailsWith<IllegalArgumentException> { keys.publicKeyFromBytes(ByteArray(size)) }
            assertEquals("a public key of ${keys.name} has ${keys.publicKeySize} bytes, not $size", failure.message)
        }
    }

    // Three bytes hold two numbers of 12 bits, with the lowest bits first. The test sets the first and
    // the last number of the polynomials. 3329 is d01 in hex.
    @Test
    fun aNumberOf3329OrMoreIsRefused() {
        val last = keys.publicKeySize - 32 - 1
        bytes[0] = 0x00
        bytes[1] = 0x0d
        bytes[last - 1] = 0x00
        bytes[last] = 0xd0.toByte()
        assertEquals(bytesToHex(bytes), bytesToHex(keys.publicKeyFromBytes(bytes).toBytes()), "3328 is allowed")

        for ((index, value) in listOf(0 to 0x01, last - 1 to 0x10)) {
            val changed = bytes.copyOf()
            changed[index] = value.toByte()
            val failure = assertFailsWith<IllegalArgumentException> { keys.publicKeyFromBytes(changed) }
            assertEquals("the public key holds a number of 3329 or more", failure.message)
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val expected = bytesToHex(bytes)
        val publicKey = keys.publicKeyFromBytes(bytes)
        bytes.fill(2)
        publicKey.toBytes().fill(3)

        assertEquals(expected, bytesToHex(publicKey.toBytes()))
        val encapsulation = publicKey.encapsulate()
        assertEquals(bytesToHex(encapsulation.sharedSecret), bytesToHex(keys.privateKey().decapsulate(encapsulation.ciphertext)))
    }

    @Test
    fun eachEncapsulationHasANewSecret() {
        val publicKey = keys.publicKeyFromBytes(bytes)
        val encapsulations = List(4) { publicKey.encapsulate() }

        assertEquals(4, encapsulations.map { bytesToHex(it.sharedSecret) }.toSet().size)
        assertEquals(4, encapsulations.map { bytesToHex(it.ciphertext) }.toSet().size)
        assertEquals(List(4) { keys.ciphertextSize }, encapsulations.map { it.ciphertext.size })
    }

    @Test
    fun keysWithTheSameBytesAreEqual() {
        val publicKey = keys.publicKeyFromBytes(bytes)

        assertEquals(keys.privateKey().publicKey, publicKey)
        assertEquals(keys.privateKey().publicKey.hashCode(), publicKey.hashCode())
        // One bit of the seed of the matrix, at the end.
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 1).toByte()
        assertNotEquals(publicKey, keys.publicKeyFromBytes(bytes))
        assertNotEquals<Any>(publicKey, keys.name)
    }

    @Test
    fun theTextOfAKeyHasItsBytes() {
        assertEquals("${keys.name} public key ${bytesToHex(bytes)}", keys.publicKeyFromBytes(bytes).toString())
    }
}

internal class MlKem512PublicKeyTest : MlKemPublicKeyTest<MlKem512.PublicKey>(mlKem512Keys)

internal class MlKem768PublicKeyTest : MlKemPublicKeyTest<MlKem768.PublicKey>(mlKem768Keys)

internal class MlKem1024PublicKeyTest : MlKemPublicKeyTest<MlKem1024.PublicKey>(mlKem1024Keys)
