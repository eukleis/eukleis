package dev.eukleis.ciphers.aes

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

class Aes256CtrTest {
    // The counter of a message changes its highest byte after 256 MiB, and no other test has a text of
    // that size. `openssl enc -aes-256-ctr` of OpenSSL 4.1.1 gave the expected bytes.
    @Test
    fun theCounterHasFourBytesWithTheHighestFirst() {
        val stream = Aes256Ctr(
            Aes256(key = ByteArray(32) { it.toByte() }),
            nonce = hex("202122232425262728292a2b"),
            counter = 0x00fffffe,
        )
        val expected = "129df7a1c7a4a794ef912391cd9000cb" +
            "0726ecc8a28b5df71533d54ce1039265" +
            "4759a2bb0fcbe1fbf499d2032bdb3c43" +
            "8f7baa21717a90d0db313ad91011b7ce" +
            "1e31f2ec98c1bf87433f08c967b6bd8b"
        assertEquals(expected, bytesToHex(ByteArray(80).also { stream.xor(it) }))
    }
}
