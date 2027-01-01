package dev.eukleis.ciphers

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What every cipher does, whatever its algorithm is. Each test runs with each cipher. */
class AeadTest {
    private class Cipher(val name: String, val nonceSize: Int, val of: (key: ByteArray) -> Aead) {
        /** The nonce whose last bytes hold [number]. */
        fun nonce(number: Int): ByteArray = ByteArray(nonceSize).also {
            it[nonceSize - 1] = number.toByte()
            it[nonceSize - 2] = (number shr 8).toByte()
        }
    }

    private val ciphers = listOf(
        Cipher("ChaCha20-Poly1305", 12, ::ChaCha20Poly1305),
        Cipher("XChaCha20-Poly1305", 24, ::XChaCha20Poly1305),
        Cipher("AES-256-GCM", 12, ::Aes256Gcm),
    )
    private val key = ByteArray(32) { it.toByte() }
    private val plaintext = "attack at dawn".encodeToByteArray()
    private val associatedData = "message 7".encodeToByteArray()

    @Test
    fun keysOfAnotherSizeAreRefused() {
        for (cipher in ciphers) for (size in listOf(0, 16, 24, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException>(cipher.name) { cipher.of(ByteArray(size)) }
            assertEquals("a key has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun noncesOfAnotherSizeAreRefused() {
        for (cipher in ciphers) for (size in listOf(0, 8, 11, 12, 13, 16, 23, 24, 25, 32) - cipher.nonceSize) {
            val aead = cipher.of(key)
            val message = "a nonce has ${cipher.nonceSize} bytes, not $size"

            val encrypting = assertFailsWith<IllegalArgumentException> { aead.encrypt(plaintext, ByteArray(size)) }
            assertEquals(message, encrypting.message)
            // The nonce can come from another party, so this is a message that is not valid.
            val decrypting = assertFailsWith<InvalidCiphertextException> { aead.decrypt(ByteArray(40), ByteArray(size)) }
            assertEquals(message, decrypting.message)
        }
    }

    @Test
    fun aNonceIsForOneMessage() {
        for (cipher in ciphers) {
            val aead = cipher.of(key)
            aead.encrypt(plaintext, cipher.nonce(1), associatedData)

            for (text in listOf(plaintext, "attack at dusk".encodeToByteArray(), ByteArray(0))) {
                val failure = assertFailsWith<IllegalStateException>(cipher.name) { aead.encrypt(text, cipher.nonce(1)) }
                assertEquals("this object has encrypted a message under this nonce before", failure.message)
            }
            aead.encrypt(plaintext, cipher.nonce(2), associatedData)
        }
    }

    // Counters, and nonces that differ from the first one in one bit, for each bit of a nonce
    @Test
    fun everyNewNonceIsAcceptedAndEveryOldOneRefused() {
        for (cipher in ciphers) {
            val counters = List(1000) { cipher.nonce(it) }
            val singleBits = List(8 * cipher.nonceSize) { bit ->
                cipher.nonce(0).also { it[bit / 8] = (1 shl (bit % 8)).toByte() }
            }
            // The counters 1, 2, 4 and so on up to 512 have a single bit too.
            val nonces = (counters + singleBits).distinctBy { bytesToHex(it) }
            assertEquals(1000 + 8 * cipher.nonceSize - 10, nonces.size)

            val aead = cipher.of(key)
            for (nonce in nonces) aead.encrypt(ByteArray(0), nonce)
            for (nonce in nonces) {
                assertFailsWith<IllegalStateException>(bytesToHex(nonce)) { aead.encrypt(ByteArray(0), nonce) }
            }
        }
    }

    // A caller can count in one array.
    @Test
    fun theCipherRemembersTheNonceAndNotTheArray() {
        for (cipher in ciphers) {
            val aead = cipher.of(key)
            val nonce = cipher.nonce(1)
            aead.encrypt(plaintext, nonce)
            nonce[0]++
            aead.encrypt(plaintext, nonce)

            assertFailsWith<IllegalStateException>(cipher.name) { aead.encrypt(plaintext, cipher.nonce(1)) }
        }
    }

    // The KDoc names these limits of the check.
    @Test
    fun decryptingAndOtherObjectsUseUpNoNonce() {
        for (cipher in ciphers) {
            val sender = cipher.of(key)
            val receiver = cipher.of(key)
            val ciphertext = sender.encrypt(plaintext, cipher.nonce(1))
            repeat(2) { assertEquals(bytesToHex(plaintext), bytesToHex(receiver.decrypt(ciphertext, cipher.nonce(1)))) }

            assertEquals(bytesToHex(ciphertext), bytesToHex(receiver.encrypt(plaintext, cipher.nonce(1))))
        }
    }

    @Test
    fun aChangedBitIsNoticed() {
        for (cipher in ciphers) {
            val nonce = cipher.nonce(1)
            val ciphertext = cipher.of(key).encrypt(plaintext, nonce, associatedData)
            val parts = listOf("key" to key, "ciphertext" to ciphertext, "nonce" to nonce, "associated data" to associatedData)
            for ((changed, original) in parts) for (bit in 0 until 8 * original.size) {
                fun part(name: String, bytes: ByteArray): ByteArray =
                    if (name == changed) bytes.copyOf().also { it[bit / 8] = (it[bit / 8].toInt() xor (1 shl (bit % 8))).toByte() } else bytes

                val aead = cipher.of(part("key", key))
                val failure = assertFailsWith<InvalidCiphertextException>("${cipher.name}, bit $bit of the $changed") {
                    aead.decrypt(part("ciphertext", ciphertext), part("nonce", nonce), part("associated data", associatedData))
                }
                assertEquals("the tag does not match the key, the nonce, the ciphertext and the associated data", failure.message)
            }
        }
    }

    @Test
    fun aCiphertextOfAnotherLengthIsNotValid() {
        for (cipher in ciphers) {
            val aead = cipher.of(key)
            val ciphertext = aead.encrypt(plaintext, cipher.nonce(1), associatedData)
            for (size in 0..ciphertext.size + 1) {
                if (size == ciphertext.size) continue
                val failure = assertFailsWith<InvalidCiphertextException>("$size bytes") {
                    aead.decrypt(ciphertext.copyOf(size), cipher.nonce(1), associatedData)
                }
                val message = if (size < 16) {
                    "the ciphertext has $size bytes, and the tag alone has 16"
                } else {
                    "the tag does not match the key, the nonce, the ciphertext and the associated data"
                }
                assertEquals(message, failure.message)
            }
        }
    }

    // Around the ends of the blocks of the key stream and of the tag
    @Test
    fun messagesOfEveryLengthComeBack() {
        for (cipher in ciphers) {
            val aead = cipher.of(key)
            for (size in 0..200) {
                val text = ByteArray(size) { (it * it).toByte() }
                val ciphertext = aead.encrypt(text, cipher.nonce(size), text)
                assertEquals(size + 16, ciphertext.size)
                assertEquals(bytesToHex(text), bytesToHex(aead.decrypt(ciphertext, cipher.nonce(size), text)), "$size bytes")
            }
        }
    }

    // The ciphers themselves do not use these three constants.
    @Test
    fun tagSizeIsTheNumberOfBytesAfterTheText() {
        val tagSizes = listOf(ChaCha20Poly1305.TAG_SIZE, XChaCha20Poly1305.TAG_SIZE, Aes256Gcm.TAG_SIZE)

        assertEquals(tagSizes, ciphers.map { it.of(key).encrypt(ByteArray(0), it.nonce(1)).size })
    }

    @Test
    fun withoutAssociatedDataItIsEmpty() {
        for (cipher in ciphers) {
            val ciphertext = cipher.of(key).encrypt(plaintext, cipher.nonce(1))
            assertEquals(bytesToHex(cipher.of(key).encrypt(plaintext, cipher.nonce(1), ByteArray(0))), bytesToHex(ciphertext))
            assertEquals(bytesToHex(plaintext), bytesToHex(cipher.of(key).decrypt(ciphertext, cipher.nonce(1), ByteArray(0))))
            assertEquals(bytesToHex(plaintext), bytesToHex(cipher.of(key).decrypt(ciphertext, cipher.nonce(1))))
        }
    }

    @Test
    fun theArraysOfTheCallerStayAsTheyAre() {
        for (cipher in ciphers) {
            val nonce = cipher.nonce(1)
            val aead = cipher.of(key)
            val ciphertext = aead.encrypt(plaintext, nonce, associatedData)
            val arrays = listOf(key, plaintext, nonce, associatedData, ciphertext)
            val before = arrays.map { bytesToHex(it) }

            aead.decrypt(ciphertext, nonce, associatedData)
            ciphertext[0]++
            assertFailsWith<InvalidCiphertextException> { aead.decrypt(ciphertext, nonce, associatedData) }
            ciphertext[0]--
            cipher.of(key).encrypt(plaintext, nonce, associatedData)
            assertEquals(before, arrays.map { bytesToHex(it) }, cipher.name)
        }
    }

    @Test
    fun theCipherKeepsItsOwnCopyOfTheKey() {
        for (cipher in ciphers) {
            val array = key.copyOf()
            val aead = cipher.of(array)
            array.fill(0)

            val expected = cipher.of(key).encrypt(plaintext, cipher.nonce(1))
            assertEquals(bytesToHex(expected), bytesToHex(aead.encrypt(plaintext, cipher.nonce(1))), cipher.name)
        }
    }
}
