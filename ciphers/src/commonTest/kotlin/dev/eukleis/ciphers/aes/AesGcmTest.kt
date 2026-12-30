package dev.eukleis.ciphers.aes

import dev.eukleis.core.bytesToHex
import kotlin.test.Test
import kotlin.test.assertEquals

class AesGcmTest {
    // From 256 MiB on, the number of bits does not fit into an Int. No other test has a text of that size.
    @Test
    fun theLastBlockOfTheHashHoldsBothSizesInBits() {
        assertEquals("0000000000000008" + "0000000080000000", bytesToHex(sizesBlock(1, 0x10000000)))
        assertEquals("00000003fffffff8" + "0000000000000010", bytesToHex(sizesBlock(Int.MAX_VALUE, 2)))
    }
}
