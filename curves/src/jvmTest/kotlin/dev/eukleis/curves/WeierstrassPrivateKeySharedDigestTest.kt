package dev.eukleis.curves

import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

// Signing once read the array of the digest twice, first for the nonce and then for s. When another
// thread wrote to the array between the two, one nonce signed two digests, and from two such
// signatures anyone can compute the private key. The test runs on the JVM, where it can start a
// thread that shares the array.
class WeierstrassPrivateKeySharedDigestTest {
    @Test
    fun aDigestThatChangesDuringTheCallGetsItsOwnNonceOnSecp256k1() = oneNonceSignsOneDigest(secp256k1Keys)

    @Test
    fun aDigestThatChangesDuringTheCallGetsItsOwnNonceOnP256() = oneNonceSignsOneDigest(p256Keys)

    private fun <K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>> oneNonceSignsOneDigest(curve: CurveKeys<K, S>) {
        val privateKey = curve.generatePrivateKey()
        val digests = listOf(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        // r depends on the nonce only.
        val signatures = digests.associate { digest ->
            val signature = privateKey.signDigest(digest)
            rOf(signature) to signature
        }

        val shared = digests[0].copyOf()
        val isDone = AtomicBoolean(false)
        val writer = thread(isDaemon = true) {
            while (!isDone.get()) for (digest in digests) digest.copyInto(shared)
        }
        try {
            // A signature of a half-written digest has another r, and is one of neither digest.
            val seen = HashSet<S>()
            var calls = 0
            while (calls < 3000 || seen.size < 2) {
                val signature = privateKey.signDigest(shared)
                val expected = signatures[rOf(signature)]
                if (expected != null) {
                    assertEquals(expected, signature, "the signature with the same nonce, after $calls calls")
                    seen += signature
                }
                calls++
            }
        } finally {
            isDone.set(true)
            writer.join()
        }
    }

    private fun rOf(signature: EcdsaSignature<*, *>): List<Byte> = signature.toCompact().take(32)
}
