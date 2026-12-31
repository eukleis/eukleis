package dev.eukleis.hashes

import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertContentEquals

class Keccak256Test : KeccakHashTest<Keccak256>(keccak256ShortMsg, blockSize = 136, ::Keccak256, ::keccak256) {
    // Ethereum names both digests: the first is the code hash of an account without code, and the
    // second the root of an empty Merkle Patricia trie, whose content is the byte 80.
    @Test
    fun digestsMatchTheConstantsOfEthereum() {
        assertContentEquals(
            hex("c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470"),
            keccak256(ByteArray(0)),
        )
        assertContentEquals(
            hex("56e81f171bcc55a6ff8345e692c0f86e5b48e01b996cadc001622fb5e363b421"),
            keccak256(byteArrayOf(0x80.toByte())),
        )
    }
}
