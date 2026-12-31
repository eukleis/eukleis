package dev.eukleis.hashes

import dev.eukleis.testkit.VectorFile
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** The tests that the four sizes of SHA-3 share, besides those of [KeccakHashTest]. */
abstract class Sha3Test<H : KeccakHash<H>>(
    messages: VectorFile,
    private val checkpoints: VectorFile,
    blockSize: Int,
    newHash: () -> H,
    private val hash: (ByteArray) -> ByteArray,
) : KeccakHashTest<H>(messages, blockSize, newHash, hash) {
    // Section 6.2.3 of NIST's "The Secure Hash Algorithm 3 Validation System": each checkpoint is
    // the last of 1,000 digests, each one of the digest before it, and seeds the next 1,000.
    @Test
    fun digestsMatchTheNistMonteCarloCheckpoints() {
        var last = checkpoints.cases.first().bytes("Seed")

        checkpoints.forEachCase({ "MD" in it }) { case ->
            repeat(1_000) { last = hash(last) }
            assertContentEquals(case.bytes("MD"), last)
        }
    }
}

class Sha3_224Test : Sha3Test<Sha3_224>(sha3_224ShortMsg, sha3_224Monte, blockSize = 144, ::Sha3_224, ::sha3_224)

class Sha3_256Test : Sha3Test<Sha3_256>(sha3_256ShortMsg, sha3_256Monte, blockSize = 136, ::Sha3_256, ::sha3_256)

class Sha3_384Test : Sha3Test<Sha3_384>(sha3_384ShortMsg, sha3_384Monte, blockSize = 104, ::Sha3_384, ::sha3_384)

class Sha3_512Test : Sha3Test<Sha3_512>(sha3_512ShortMsg, sha3_512Monte, blockSize = 72, ::Sha3_512, ::sha3_512) {
    // Up to 102 blocks. All functions of Keccak share the code that takes in blocks.
    @Test
    fun digestsOfLongMessagesMatchTheNistVectors() {
        sha3_512LongMsg.forEachCase { case -> assertContentEquals(case.bytes("MD"), sha3_512(message(case))) }
    }
}
