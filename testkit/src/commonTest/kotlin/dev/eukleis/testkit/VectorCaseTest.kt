package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reads typed values from the cases of the vector files that `testkit/build.gradle.kts` declares. */
class VectorCaseTest {
    @Test
    fun readsAHexValueAsBytes() {
        val oneByteMessage = sha256ShortMsg.cases[1]
        val emptyCiphertext = aes256GcmDecrypt.cases.first()

        assertContentEquals(byteArrayOf(0xd3.toByte()), oneByteMessage.bytes("Msg"))
        assertContentEquals(byteArrayOf(), emptyCiphertext.bytes("CT"))
    }

    @Test
    fun readsADecimalValueAsANumber() {
        val longest = sha256ShortMsg.cases.last()

        assertEquals(512, longest.int("Len"))
        assertEquals(32, longest.int("L"))
    }

    @Test
    fun readsAListValueAsItsElements() {
        val (two, one, none) = flagLists.cases

        assertEquals(listOf("CompressedPublic", "CompressedPoint"), two.list("flags"))
        assertEquals(listOf("Pseudorandom"), one.list("flags"))
        assertEquals(emptyList<String>(), none.list("flags"))
    }

    @Test
    fun tellsWhetherACaseHasAValue() {
        val (passes, fails) = aes256GcmDecrypt.cases

        assertEquals("line 13", passes.id)
        assertFalse("FAIL" in passes)
        assertEquals("line 21", fails.id)
        assertTrue("FAIL" in fails)
        assertTrue("Keylen" in fails, "the parameters of the group count too")
    }

    @Test
    fun namesTheFileAndTheCaseWhenAValueIsMissing() {
        val case = sha256ShortMsg.cases.first()

        val error = assertFailsWith<IllegalArgumentException> { case["Seed"] }

        assertEquals("nist-cavp/SHA256ShortMsg.rsp, line 8 has no \"Seed\"", error.message)
        assertNull(case.getOrNull("Seed"))
    }
}
