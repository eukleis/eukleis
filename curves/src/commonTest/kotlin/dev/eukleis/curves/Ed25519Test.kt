package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class Ed25519PrivateKeyTest {
    private val seed = ByteArray(32) { 7 }

    private fun privateKey(bytes: ByteArray) = Ed25519.PrivateKey.fromBytes(bytes)

    @Test
    fun theSignaturesOfRfc8032Match() {
        rfc8032Ed25519.forEachCase { case ->
            val privateKey = privateKey(case.bytes("SecretKey"))

            assertEquals(case["PublicKey"], bytesToHex(privateKey.publicKey.toBytes()))
            assertEquals(case["Signature"], bytesToHex(privateKey.sign(case.bytes("Message"))))
        }
    }

    // The RFC has five signatures. These are of messages with lengths around the ends of the blocks of
    // SHA-512. `src/commonTest/vectors/edwards.py` writes them.
    @Test
    fun theSignaturesOfMoreMessagesMatch() {
        edwardsSignatures.forEachCase { case ->
            val privateKey = privateKey(case.bytes("seed"))

            assertEquals(case["publicKey"], bytesToHex(privateKey.publicKey.toBytes()))
            assertEquals(case["signature"], bytesToHex(privateKey.sign(case.bytes("message"))))
        }
    }

    // The message is exact, so that it cannot hold bytes of a key. 64 bytes are the seed and the
    // public key, as other libraries export them.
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

    // Signing overwrites copies of the key and of the message.
    @Test
    fun aKeyAndAMessageAreTheSameAfterTheirUse() {
        val privateKey = privateKey(seed)
        val message = ByteArray(100) { it.toByte() }
        val first = bytesToHex(privateKey.sign(message))

        assertEquals(first, bytesToHex(privateKey.sign(message)))
        assertEquals(bytesToHex(seed), bytesToHex(privateKey.toBytes()))
        assertEquals(bytesToHex(ByteArray(100) { it.toByte() }), bytesToHex(message))
    }

    @Test
    fun newKeysDiffer() {
        val keys = List(4) { bytesToHex(Ed25519.PrivateKey.generate().toBytes()) }
        assertEquals(4, keys.toSet().size)
    }

    @Test
    fun aNewKeySignsForItsPublicKey() {
        val privateKey = Ed25519.PrivateKey.generate()
        val message = "message".encodeToByteArray()
        val signature = privateKey.sign(message)

        assertTrue(privateKey.publicKey.verify(signature, message))
        assertTrue(privateKey.publicKey.verifyStrict(signature, message))
    }

    @Test
    fun theTextOfAKeyHoldsOnlyTheName() {
        assertEquals("Ed25519 private key", privateKey(seed).toString())
    }
}

class Ed25519PublicKeyTest {
    private val privateKey = Ed25519.PrivateKey.fromBytes(ByteArray(32) { 7 })
    private val message = "message".encodeToByteArray()
    private val signature = privateKey.sign(message)

    private fun publicKey(hex: String) = Ed25519.PublicKey.fromBytes(hex(hex))

    /** What verify and verifyStrict say about one signature. */
    private fun answers(publicKey: String, signature: ByteArray, message: ByteArray): List<Boolean> =
        with(publicKey(publicKey)) { listOf(verify(signature, message), verifyStrict(signature, message)) }

    // "acceptable" are signatures for a public key of small order, or with a part of small order.
    // Case 151 is another encoding of the identity for R, and ZIP 215 accepts such encodings.
    @Test
    fun theSignaturesOfWycheproofMatch() {
        ed25519Wycheproof.forEachCase { case ->
            val isAccepted = case["result"] != "invalid" || case.id == "tcId 151"
            val isAcceptedStrictly = case["result"] != "invalid" && "SmallOrderPublicKey" !in case.list("flags")

            assertEquals(
                listOf(isAccepted, isAcceptedStrictly),
                answers(case["publicKey.pk"], case.bytes("sig"), case.bytes("msg")),
                case["comment"],
            )
        }
    }

    // The 12 cases of "Taming the many EdDSAs", table 5 of <https://eprint.iacr.org/2020/1244>. What
    // is special about each one:
    @Test
    fun theDisputedSignaturesFollowTheTwoRules() {
        val expected = listOf(
            // The public key and R have a small order.
            listOf(true, false),
            // The public key has a small order.
            listOf(true, false),
            // R has a small order.
            listOf(true, true),
            // Both have a part of small order, and the two parts cancel out.
            listOf(true, true),
            // The same, but they cancel out only after the multiplication by 8.
            listOf(true, true),
            // The signature is valid only when 8 multiplies the points and not the challenge.
            listOf(true, true),
            // S is the order of the base point or more.
            listOf(false, false),
            listOf(false, false),
            // R has another encoding. The signer hashed the canonical one in the first case, and this
            // one in the second.
            listOf(false, false),
            listOf(true, false),
            // The public key has another encoding. It has a small order, so the hash does not count.
            listOf(true, false),
            listOf(true, false),
        )

        val cases = ed25519Speccheck.cases
        assertEquals(expected, cases.map { answers(it["pub_key"], it.bytes("signature"), it.bytes("message")) })
    }

    // The signer of a case with the flag reencoded_k hashed other bytes than those of the signature.
    @Test
    fun theEdgeCasesOfCctvFollowTheTwoRules() {
        val refusedStrictly = setOf("low_order_A", "non_canonical_A", "non_canonical_R")

        fun flags(case: VectorCase) = if ("flags" in case) case.list("flags") else emptyList()

        ed25519Cctv.forEachCase({ "reencoded_k" !in flags(it) }) { case ->
            val isAcceptedStrictly = flags(case).none { it in refusedStrictly }

            assertEquals(
                listOf(true, isAcceptedStrictly),
                answers(case["key"], case.bytes("sig"), case["msg"].encodeToByteArray()),
                flags(case).toString(),
            )
        }
    }

    @Test
    fun everyBitOfASignatureCounts() {
        val publicKey = privateKey.publicKey

        for (bit in 0 until 8 * 64) {
            val changed = signature.copyOf()
            changed[bit / 8] = (changed[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertFalse(publicKey.verify(changed, message), "bit $bit")
            assertFalse(publicKey.verifyStrict(changed, message), "bit $bit")
        }
    }

    @Test
    fun aSignatureIsValidOnlyForItsMessageAndItsKey() {
        val otherKey = Ed25519.PrivateKey.fromBytes(ByteArray(32) { 8 }).publicKey

        for (other in listOf("", "messagf", "message ").map { it.encodeToByteArray() }) {
            assertFalse(privateKey.publicKey.verify(signature, other))
            assertFalse(privateKey.publicKey.verifyStrict(signature, other))
        }
        assertFalse(otherKey.verify(signature, message))
        assertFalse(otherKey.verifyStrict(signature, message))
    }

    // Wycheproof has shorter and longer signatures too, but not these.
    @Test
    fun aSignatureWithAnotherLengthIsNotValid() {
        for (size in listOf(0, 32, 63, 65, 128)) {
            assertFalse(privateKey.publicKey.verify(signature.copyOf(size), message), "$size bytes")
            assertFalse(privateKey.publicKey.verifyStrict(signature.copyOf(size), message), "$size bytes")
        }
    }

    @Test
    fun verifyingLeavesTheArraysOfTheCaller() {
        val (ownSignature, ownMessage) = signature.copyOf() to message.copyOf()
        privateKey.publicKey.verify(ownSignature, ownMessage)
        privateKey.publicKey.verifyStrict(ownSignature, ownMessage)

        assertEquals(bytesToHex(signature), bytesToHex(ownSignature))
        assertEquals(bytesToHex(message), bytesToHex(ownMessage))
    }

    @Test
    fun otherLengthsAreRefused() {
        for (size in listOf(0, 1, 31, 33, 64)) {
            val failure = assertFailsWith<IllegalArgumentException> { Ed25519.PublicKey.fromBytes(ByteArray(size) { 1 }) }
            assertEquals("a public key has 32 bytes, not $size", failure.message)
        }
    }

    @Test
    fun bytesThatAreNoPointAreRefused() {
        edwardsEncodings.forEachCase({ it["point"] == "none" }) { case ->
            val failure = assertFailsWith<IllegalArgumentException> { publicKey(case["bytes"]) }
            assertEquals("the public key is not a point of the curve", failure.message)
        }
    }

    // The signer hashed the public key as it was sent. So a key keeps its bytes, also when they are
    // not the canonical encoding.
    @Test
    fun aKeyKeepsItsBytes() {
        edwardsEncodings.forEachCase({ it["point"] != "none" }) { case ->
            assertEquals(case["bytes"], bytesToHex(publicKey(case["bytes"]).toBytes()))
        }
    }

    @Test
    fun aKeyDoesNotChangeWithTheArraysOfTheCaller() {
        val bytes = privateKey.publicKey.toBytes()
        val expected = bytesToHex(bytes)
        val publicKey = Ed25519.PublicKey.fromBytes(bytes)
        bytes.fill(2)
        publicKey.toBytes().fill(3)

        assertEquals(expected, bytesToHex(publicKey.toBytes()))
        assertTrue(publicKey.verify(signature, message))
    }

    @Test
    fun keysWithTheSameBytesAreEqual() {
        val publicKey = privateKey.publicKey
        val same = Ed25519.PublicKey.fromBytes(publicKey.toBytes())

        assertEquals(publicKey, same)
        assertEquals(publicKey.hashCode(), same.hashCode())
        assertNotEquals(publicKey, Ed25519.PrivateKey.fromBytes(ByteArray(32) { 8 }).publicKey)
        assertNotEquals<Any>(publicKey, "Ed25519")
    }

    // A signature for one of the two is not valid for the other, because their bytes are hashed.
    @Test
    fun twoEncodingsOfOnePointAreNotEqual() {
        assertNotEquals(publicKey("01" + "00".repeat(31)), publicKey("01" + "00".repeat(30) + "80"))
    }

    @Test
    fun theTextOfAKeyHasItsBytes() {
        val bytes = "01" + "00".repeat(30) + "80"
        assertEquals("Ed25519 public key $bytes", publicKey(bytes).toString())
    }
}
