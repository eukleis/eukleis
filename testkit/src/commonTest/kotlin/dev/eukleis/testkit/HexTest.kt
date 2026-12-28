package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class HexTest {
    @Test
    fun decodesBothCases() {
        assertContentEquals(byteArrayOf(0x00, 0x7f, -0x80, -0x01), hex("007f80FF"))
    }

    @Test
    fun ignoresWhitespace() {
        assertContentEquals(byteArrayOf(0x01, 0x02, 0x03), hex("01 02\n  03"))
    }

    @Test
    fun rejectsBadInput() {
        assertFailsWith<IllegalArgumentException> { hex("0") }
        assertFailsWith<IllegalArgumentException> { hex("zz") }
    }
}
