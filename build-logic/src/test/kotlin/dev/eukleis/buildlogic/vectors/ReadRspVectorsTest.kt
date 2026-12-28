package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReadRspVectorsTest {
    private fun read(vararg lines: String): ParsedVectors =
        readVectors(VectorRequest("nist-cavp/example.rsp", VectorFormat.RSP), lines.joinToString("\r\n", postfix = "\r\n"))

    @Test
    fun `groups cases under the bracket lines above them`() {
        val vectors = read(
            "# CAVS 14.0",
            "",
            "[Keylen = 256]",
            "[Taglen = 128]",
            "",
            "Count = 0",
            "Key = 00ff",
            "PT = ",
            "",
            "Count = 1",
            "Key = 01",
            "FAIL",
            "",
            "[Keylen = 256]",
            "[Taglen = 96]",
            "",
            "Count = 0",
            "Key = 02",
        )

        assertEquals(
            listOf(
                ParsedGroup(
                    mapOf("Keylen" to "256", "Taglen" to "128"),
                    listOf(
                        ParsedCase("line 6", mapOf("Count" to "0", "Key" to "00ff", "PT" to "")),
                        ParsedCase("line 10", mapOf("Count" to "1", "Key" to "01", "FAIL" to "")),
                    ),
                ),
                ParsedGroup(
                    mapOf("Keylen" to "256", "Taglen" to "96"),
                    listOf(ParsedCase("line 17", mapOf("Count" to "0", "Key" to "02"))),
                ),
            ),
            vectors.groups,
        )
    }

    @Test
    fun `rejects a bracket line that holds several parameters`() {
        val error = assertThrows(GradleException::class.java) {
            read("[Keylen = 128]", "[Alen = 0, Plen = 0]", "", "Count = 0")
        }

        assertEquals("nist-cavp/example.rsp: line 2 holds several parameters in one pair of brackets", error.message)
    }

    @Test
    fun `rejects a line of hex digits without a name, which a wrapped value leaves behind`() {
        val error = assertThrows(GradleException::class.java) {
            read("Count = 0", "Msg = 00", "  0102", "MD = aa")
        }

        assertEquals(
            "nist-cavp/example.rsp: line 3 holds only hex digits, like the rest of a value that was wrapped. Write each value on one line",
            error.message,
        )
    }

    @Test
    fun `rejects a case that gives a field twice`() {
        val error = assertThrows(GradleException::class.java) {
            read("Count = 0", "Key = 00", "Key = 01")
        }

        assertEquals("nist-cavp/example.rsp: line 3 repeats the field \"Key\"", error.message)
    }
}
