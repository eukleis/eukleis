package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorSourceTest {
    private fun oneCase(vararg fields: Pair<String, String>): ParsedVectors =
        ParsedVectors(listOf(ParsedGroup(emptyMap(), listOf(ParsedCase("line 1", mapOf(*fields))))))

    /** The content of every string constant in [source], in order. None of them has an escape. */
    private fun stringConstants(source: String): List<String> =
        Regex("\"([^\"]*)\"").findAll(source).map { it.groupValues[1] }.toList()

    @Test
    fun `splits the data into string constants of at most 30,000 characters`() {
        val message = "ab".repeat(40_000)

        val source = vectorSource("dev.eukleis.example", "longMessage", "nist-cavp/example.rsp", oneCase("Msg" to message))

        val data = stringConstants(source).filter { it != "nist-cavp/example.rsp" }
        assertEquals(listOf(30_000, 30_000), data.dropLast(1).map { it.length })
        assertTrue("the last piece is not longer than the others", data.last().length in 1..30_000)
        assertTrue("the pieces in order hold the whole value", message in data.joinToString(""))
    }

    @Test
    fun `gives each string constant a function of its own`() {
        val source = vectorSource("dev.eukleis.example", "longMessage", "nist-cavp/example.rsp", oneCase("Msg" to "ab".repeat(40_000)))

        val functions = source.split("\nprivate fun ").drop(1)
        assertEquals(3, functions.size)
        assertEquals(listOf(1, 1, 1), functions.map { stringConstants(it).size })
    }

    @Test
    fun `writes only plain ASCII without template or escape characters into the string constants`() {
        val source = vectorSource(
            "dev.eukleis.example",
            "odd",
            "wycheproof/example.json",
            oneCase("comment" to "50% of \$x = \"\\n\", caf\u00e9 \u6f22 \ud83d\ude00;\tend\r\n"),
        )

        val data = stringConstants(source).filter { it != "wycheproof/example.json" }.joinToString("")
        val allowed = ('a'..'z') + ('A'..'Z') + ('0'..'9') + " _-.:/()+%,;=".toList()
        assertTrue("the plain part of the value is there as written: $data", " of " in data && "caf" in data)
        assertEquals(emptyList<Char>(), data.filter { it !in allowed }.toList())
    }

    @Test
    fun `declares the property in the package, with the path and the number of cases`() {
        val vectors = ParsedVectors(
            listOf(
                ParsedGroup(mapOf("L" to "32"), listOf(ParsedCase("line 3", mapOf("Len" to "0")), ParsedCase("line 6", mapOf("Len" to "8")))),
                ParsedGroup(mapOf("L" to "64"), listOf(ParsedCase("line 11", mapOf("Len" to "0")))),
            ),
        )

        val source = vectorSource("dev.eukleis.hashes", "sha256ShortMsg", "nist-cavp/SHA256ShortMsg.rsp", vectors)

        assertTrue(source, "\npackage dev.eukleis.hashes\n" in source)
        assertTrue(source, "\ninternal val sha256ShortMsg: VectorFile by lazy {\n" in source)
        assertTrue(source, "path = \"nist-cavp/SHA256ShortMsg.rsp\"," in source)
        assertTrue(source, "caseCount = 3," in source)
    }

    @Test
    fun `rejects a path that a string constant could not hold as written`() {
        val error = assertThrows(GradleException::class.java) {
            vectorSource("dev.eukleis.hashes", "sha256", "nist/\$odd.rsp", oneCase("Len" to "0"))
        }

        assertEquals("nist/\$odd.rsp: a vector file path may hold only letters, digits and the characters . _ - /", error.message)
    }
}
