package dev.eukleis.curves

import dev.eukleis.curves.edwards.TextbookEdwardsCurve
import dev.eukleis.curves.edwards.TextbookEdwardsPoint
import dev.eukleis.curves.modular.DIGITS
import dev.eukleis.curves.modular.LIMBS
import dev.eukleis.curves.modular.LIMB_BITS
import dev.eukleis.hashes.sha512
import dev.eukleis.testkit.HeapDump
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What the computations with a private key leave on the heap: the bytes, the scalars and the points. */
class Ed25519ClearingTest {
    private val textbook = TextbookEdwardsCurve
    private val seed = ByteArray(32) { 7 }
    private val otherSeed = ByteArray(32) { 9 }
    private val message = ByteArray(5) { 1 }

    @Test
    fun publicKeyLeavesNoSecret() {
        val heaps = heapsAfter { Ed25519.PrivateKey.fromBytes(seed).publicKey }
        val otherHeaps = heapsAfter { Ed25519.PrivateKey.fromBytes(otherSeed).publicKey }

        val secrets = Secrets()
        assertEquals(secrets.publicKey.toList(), Ed25519.PrivateKey.fromBytes(seed).publicKey.toBytes().toList())
        assertNoBytesOf(secrets, heaps)
        // The public key object comes from the bytes of the public key, which takes a square root.
        val reading = heapsAfter { Ed25519.PublicKey.fromBytes(secrets.publicKey) }
        val unexpected = numbersOf(heaps) - numbersOf(otherHeaps) - numbersOf(reading) - numbersOf(secrets.pointOfScalar)
        assertEquals(emptySet(), unexpected, "numbers that depend on the key")
    }

    @Test
    fun signLeavesNoSecret() {
        val privateKey = Ed25519.PrivateKey.fromBytes(seed)
        val otherPrivateKey = Ed25519.PrivateKey.fromBytes(otherSeed)
        val heaps = heapsAfter { privateKey.sign(message) }
        val otherHeaps = heapsAfter { otherPrivateKey.sign(message) }

        val secrets = Secrets()
        assertEquals(secrets.signature.toList(), privateKey.sign(message).toList(), "the signature of the steps that the test looks for")
        assertNoBytesOf(secrets, heaps)
        // R is a part of the signature.
        assertEquals(numbersOf(secrets.pointOfNonce), numbersOf(heaps) - numbersOf(otherHeaps), "numbers that depend on the key")
    }

    @Test
    fun fromBytesMakesNoCopyOfAnArrayWithAnotherSize() {
        val bytes = ByteArray(64) { 7 }
        val heap = HeapDump.after { assertFailsWith<IllegalArgumentException> { Ed25519.PrivateKey.fromBytes(bytes) } }

        assertEquals(1, heap.byteArrays(64).count { it == bytes.toList() }, "arrays with the key, one of them the caller's")
    }

    /** The heap after each of two calls of [function]. */
    private fun heapsAfter(function: () -> Unit): List<HeapDump> = List(2) { HeapDump.after(function) }

    private fun assertNoBytesOf(secrets: Secrets, heaps: List<HeapDump>) {
        for (heap in heaps) {
            val arrays = (heap.byteArrays(32) + heap.byteArrays(64)).toSet()
            val found = secrets.bytes.filterValues { it.toList() in arrays || it.reversed() in arrays }
            assertEquals(emptySet(), found.keys, "byte arrays on the heap")
            assertEquals(listOf(List(DIGITS) { 0 }), heap.digits().distinct())
        }
    }

    /**
     * The values mod p of all arrays that can be the limbs of a number, also of a scalar, and that
     * every call left. The JDK generates classes while the tests run, with arrays of the same size.
     * These differ from call to call.
     */
    private fun numbersOf(heaps: List<HeapDump>): Set<BigInteger> = heaps.map { heap ->
        heap.intArrays(LIMBS).map { limbs ->
            limbs.foldRight(BigInteger.ZERO) { limb, higher -> higher.shiftLeft(LIMB_BITS) + limb.toBigInteger() }.mod(textbook.p)
        }.toSet()
    }.reduce(Set<BigInteger>::intersect)

    /** x, y and t of a point whose z is 1. */
    private fun numbersOf(point: TextbookEdwardsPoint): Set<BigInteger> = setOf(point.x, point.y, (point.x * point.y).mod(textbook.p))

    /** The steps of RFC 8032, sections 5.1.5 and 5.1.6. */
    private inner class Secrets {
        private val digest = sha512(seed)
        private val clampedDigest = digest.copyOf().also {
            it[0] = (it[0].toInt() and 0xf8).toByte()
            it[31] = (it[31].toInt() and 0x7f or 0x40).toByte()
        }
        private val scalar = clampedDigest.copyOf(32)
        val pointOfScalar = textbook.multiple(numberOf(scalar), textbook.base)
        val publicKey = encodingOf(pointOfScalar)

        private val prefix = digest.copyOfRange(32, 64)
        private val nonceDigest = sha512(prefix + message)
        private val nonce = numberOf(nonceDigest).mod(textbook.n)
        val pointOfNonce = textbook.multiple(nonce, textbook.base)
        private val r = encodingOf(pointOfNonce)

        // Anyone can compute the challenge, and with it the scalar from this product.
        private val challenge = numberOf(sha512(r + publicKey + message)).mod(textbook.n)
        private val challengeTimesScalar = (challenge * numberOf(scalar)).mod(textbook.n)
        val signature = r + bytesOf((nonce + challengeTimesScalar).mod(textbook.n))

        val bytes = mapOf(
            "the digest of the private key" to digest,
            "the digest with the fixed bits" to clampedDigest,
            "the scalar" to scalar,
            "the scalar without the fixed bits" to digest.copyOf(32),
            "the prefix" to prefix,
            "the digest of the nonce" to nonceDigest,
            "the nonce" to bytesOf(nonce),
            "the product of the challenge and the scalar" to bytesOf(challengeTimesScalar),
        )
    }

    private fun encodingOf(point: TextbookEdwardsPoint) = bytesOf(if (point.x.testBit(0)) point.y.setBit(255) else point.y)

    /** The number in [bytes], with the lowest first. */
    private fun numberOf(bytes: ByteArray) = BigInteger(1, bytes.reversedArray())

    private fun bytesOf(number: BigInteger) = ByteArray(32) { number.shiftRight(8 * it).toByte() }
}
