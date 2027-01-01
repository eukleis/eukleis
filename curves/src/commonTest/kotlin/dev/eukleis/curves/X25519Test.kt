package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class X25519PrivateKeyTest {
    private fun privateKey(bytes: ByteArray) = X25519.PrivateKey.fromBytes(bytes)

    /** The function X25519 of RFC 7748, whose two arguments are bytes. */
    private fun x25519(scalar: ByteArray, u: ByteArray): ByteArray =
        privateKey(scalar).sharedSecret(X25519.PublicKey.fromBytes(u))

    @Test
    fun theResultsOfRfc7748Match() {
        rfc7748X25519.forEachCase { case ->
            assertEquals(case["Output"], bytesToHex(x25519(case.bytes("Scalar"), case.bytes("U"))))
        }
    }

    @Test
    fun theIterationsOfRfc7748Match() {
        rfc7748Iterations.forEachCase { case ->
            var k = hex("09".padEnd(64, '0'))
            var u = k
            repeat(case.int("Iterations")) {
                val result = x25519(k, u)
                u = k
                k = result
            }
            assertEquals(case["Output"], bytesToHex(k))
        }
    }

    @Test
    fun theKeyExchangeOfRfc7748Matches() {
        rfc7748DiffieHellman.forEachCase { case ->
            val alice = privateKey(case.bytes("a"))
            val bob = privateKey(case.bytes("b"))

            assertEquals(case["Ka"], bytesToHex(alice.publicKey.toBytes()))
            assertEquals(case["Kb"], bytesToHex(bob.publicKey.toBytes()))
            assertEquals(case["K"], bytesToHex(alice.sharedSecret(bob.publicKey)))
            assertEquals(case["K"], bytesToHex(bob.sharedSecret(alice.publicKey)))
        }
    }

    @Test
    fun theSharedSecretsOfWycheproofMatch() {
        x25519Wycheproof.forEachCase({ !hasLowOrder(it) }) { case ->
            assertEquals(case["shared"], bytesToHex(x25519(case.bytes("private"), case.bytes("public"))))
        }
    }

    // RFC 7748 defines the public key as the result for the number 9. The code computes public keys
    // with a table and all other results with the ladder, so this compares the two.
    @Test
    fun thePublicKeyIsTheResultForNine() {
        val nine = hex("09".padEnd(64, '0'))
        fun check(key: ByteArray) =
            assertEquals(bytesToHex(x25519(key, nine)), bytesToHex(privateKey(key).publicKey.toBytes()), bytesToHex(key))

        // the smallest and the largest scalar
        check(ByteArray(32))
        check(ByteArray(32) { -1 })
        x25519Wycheproof.forEachCase { case -> check(case.bytes("private")) }
    }

    // The function X25519 ignores the lowest three bits and the highest one, and takes the next bit
    // for 1. The key that comes back has the bits of the caller.
    @Test
    fun anyBytesAreAKeyAndStayAsTheyAre() {
        val publicKeys = listOf("00".repeat(32), "07" + "00".repeat(30) + "c0").map { key ->
            val privateKey = privateKey(hex(key))
            assertEquals(key, bytesToHex(privateKey.toBytes()))
            privateKey.publicKey
        }

        assertEquals(publicKeys[0], publicKeys[1])
    }

    // The message is exact, so that it cannot hold bytes of a key.
    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> { privateKey(ByteArray(size) { 1 }) }
            assertEquals("a private key has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = ByteArray(32) { 1 }
        val privateKey = privateKey(bytes)
        bytes.fill(2)
        privateKey.toBytes().fill(3)

        assertEquals("01".repeat(32), bytesToHex(privateKey.toBytes()))
    }

    // Both functions overwrite a copy of the key.
    @Test
    fun aKeyIsTheSameAfterItsUse() {
        val privateKey = privateKey(privateKeyBytes)
        val first = bytesToHex(privateKey.sharedSecret(privateKey.publicKey))

        assertEquals(bytesToHex(privateKeyBytes), bytesToHex(privateKey.toBytes()))
        assertEquals(first, bytesToHex(privateKey.sharedSecret(privateKey.publicKey)))
    }

    @Test
    fun newKeysDiffer() {
        val keys = List(4) { bytesToHex(X25519.PrivateKey.generate().toBytes()) }
        assertEquals(4, keys.toSet().size)
    }

    @Test
    fun bothPartiesGetTheSameSecret() {
        val first = X25519.PrivateKey.generate()
        val second = X25519.PrivateKey.generate()

        assertEquals(
            bytesToHex(first.sharedSecret(second.publicKey)),
            bytesToHex(second.sharedSecret(first.publicKey)),
        )
    }

    @Test
    fun theTextOfAKeyHoldsOnlyTheCurve() {
        assertEquals("X25519 private key", privateKey(privateKeyBytes).toString())
    }
}

class X25519PublicKeyTest {
    private fun publicKey(hex: String) = X25519.PublicKey.fromBytes(hex(hex))

    // The cases hold all 14 encodings of the five numbers.
    @Test
    fun aKeyOfLowOrderIsRefused() {
        x25519Wycheproof.forEachCase(::hasLowOrder) { case ->
            val failure = assertFailsWith<IllegalArgumentException> { publicKey(case["public"]) }
            assertEquals("the public key is a point of low order", failure.message)
        }
    }

    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> { X25519.PublicKey.fromBytes(ByteArray(size) { 9 }) }
            assertEquals("a public key has 32 bytes, not $size", failure.message)
        }
    }

    // The cases also have keys with the highest bit set, and with numbers from p to 2^255 - 1.
    @Test
    fun aKeyKeepsItsBytes() {
        x25519Wycheproof.forEachCase({ !hasLowOrder(it) }) { case ->
            assertEquals(case["public"], bytesToHex(publicKey(case["public"]).toBytes()))
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = ByteArray(32) { 9 }
        val publicKey = X25519.PublicKey.fromBytes(bytes)
        bytes.fill(2)
        publicKey.toBytes().fill(3)

        assertEquals("09".repeat(32), bytesToHex(publicKey.toBytes()))
        assertEquals(publicKey("09".repeat(32)), publicKey)
    }

    @Test
    fun twoEncodingsOfTheSameNumberAreEqual() {
        val two = publicKey("02".padEnd(64, '0'))
        val others = listOf(
            // with the highest bit
            "02" + "00".repeat(30) + "80",
            // 2 + p, without that bit and with it
            "ef" + "ff".repeat(30) + "7f",
            "ef" + "ff".repeat(31),
        )
        for (other in others) {
            assertEquals(two, publicKey(other), other)
            assertEquals(two.hashCode(), publicKey(other).hashCode(), other)
        }
    }

    @Test
    fun keysWithOtherNumbersAreNotEqual() {
        val two = publicKey("02".padEnd(64, '0'))

        assertNotEquals(two, publicKey("03".padEnd(64, '0')))
        assertNotEquals(two, publicKey("02" + "00".repeat(30) + "40"))
        assertNotEquals<Any>(two, "X25519")
    }

    @Test
    fun theTextOfAKeyHasItsBytes() {
        val bytes = "02" + "00".repeat(30) + "80"
        assertEquals("X25519 public key $bytes", publicKey(bytes).toString())
    }
}

/** Whether the public key of a Wycheproof case is a point that every private key sends to 0. */
private fun hasLowOrder(case: VectorCase): Boolean = case["shared"].all { it == '0' }
