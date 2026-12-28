package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SelectVectorsTest {
    private val text = """
        [Keylen = 128]

        Count = 0
        Tag = aa

        Count = 1
        Tag = bb

        [Keylen = 256]

        Count = 0
        Tag = cc
    """.trimIndent()

    private fun read(where: Map<String, List<String>>): ParsedVectors =
        readVectors(VectorRequest("nist-cavp/example.rsp", VectorFormat.RSP, where), text)

    @Test
    fun `keeps the cases whose group has the wanted parameter`() {
        assertEquals(
            listOf(ParsedGroup(mapOf("Keylen" to "256"), listOf(ParsedCase("line 11", mapOf("Count" to "0", "Tag" to "cc"))))),
            read(mapOf("Keylen" to listOf("256"))).groups,
        )
    }

    @Test
    fun `keeps the cases that meet every condition, on a parameter or on a field`() {
        assertEquals(
            listOf(ParsedGroup(mapOf("Keylen" to "128"), listOf(ParsedCase("line 6", mapOf("Count" to "1", "Tag" to "bb"))))),
            read(mapOf("Keylen" to listOf("128"), "Tag" to listOf("bb", "cc"))).groups,
        )
    }

    private val flagged = """
        {
          "testGroups": [
            {
              "tests": [
                {"tcId": 1, "comment": "alone", "flags": ["ArithmeticError"]},
                {"tcId": 2, "comment": "ArithmeticError, with another flag", "flags": ["EdgeCase", "ArithmeticError"]},
                {"tcId": 3, "comment": "another flag", "flags": ["EdgeCase"]},
                {"tcId": 4, "comment": "no flag", "flags": []}
              ]
            }
          ]
        }
    """

    private fun readFlagged(where: Map<String, List<String>>): List<String> =
        readVectors(VectorRequest("wycheproof/example.json", VectorFormat.WYCHEPROOF, where), flagged)
            .groups.flatMap { group -> group.cases.map { it.id } }

    @Test
    fun `keeps the cases whose list holds a wanted value, alone or beside others`() {
        assertEquals(listOf("tcId 1", "tcId 2"), readFlagged(mapOf("flags" to listOf("ArithmeticError"))))
        assertEquals(listOf("tcId 1", "tcId 2", "tcId 3"), readFlagged(mapOf("flags" to listOf("EdgeCase", "ArithmeticError"))))
    }

    @Test
    fun `compares a value that is not a list as a whole, commas included`() {
        assertEquals(listOf("tcId 2"), readFlagged(mapOf("comment" to listOf("ArithmeticError, with another flag"))))

        val error = assertThrows(GradleException::class.java) { readFlagged(mapOf("comment" to listOf("ArithmeticError"))) }

        assertEquals("wycheproof/example.json: no test case has comment = ArithmeticError", error.message)
    }

    @Test
    fun `finds no value in an empty list`() {
        val error = assertThrows(GradleException::class.java) { readFlagged(mapOf("flags" to listOf(""))) }

        assertEquals("wycheproof/example.json: no test case has flags = ", error.message)
    }

    @Test
    fun `looks for a wanted value among the elements of a list inside an object of the group`() {
        val text = """
            {
              "testGroups": [
                {"key": {"ops": ["sign", "verify"]}, "tests": [{"tcId": 1}]},
                {"key": {"ops": ["sign"]}, "tests": [{"tcId": 2}]}
              ]
            }
        """

        val vectors = readVectors(
            VectorRequest("wycheproof/example.json", VectorFormat.WYCHEPROOF, mapOf("key.ops" to listOf("verify"))),
            text,
        )

        assertEquals(listOf("tcId 1"), vectors.groups.flatMap { group -> group.cases.map { it.id } })
    }

    @Test
    fun `compares the text of a case as a whole when its group has a list of the same name`() {
        val text = """
            {
              "testGroups": [
                {"curves": ["a", "b"], "tests": [{"tcId": 1, "curves": "a,b"}, {"tcId": 2}]}
              ]
            }
        """

        val vectors = readVectors(
            VectorRequest("wycheproof/example.json", VectorFormat.WYCHEPROOF, mapOf("curves" to listOf("a"))),
            text,
        )

        assertEquals(listOf("tcId 2"), vectors.groups.flatMap { group -> group.cases.map { it.id } })
    }

    @Test
    fun `fails when one of several wanted values is in no test case`() {
        val error = assertThrows(GradleException::class.java) { read(mapOf("Keylen" to listOf("128", "512"))) }

        assertEquals("nist-cavp/example.rsp: no test case has Keylen = 512", error.message)
    }

    @Test
    fun `reads a name from the case before the parameter of its group`() {
        val text = """
            [Tlen = 32]

            Count = 0
            Tlen = 16

            Count = 1
        """.trimIndent()

        val vectors = readVectors(VectorRequest("rfc/example.rsp", VectorFormat.RSP, mapOf("Tlen" to listOf("32"))), text)

        assertEquals(listOf("line 6"), vectors.groups.flatMap { group -> group.cases.map { it.id } })
    }

    @Test
    fun `fails when no case meets all the conditions together`() {
        // Each value is in a case, but no case with a 256-bit key has one of these tags.
        val error = assertThrows(GradleException::class.java) {
            read(mapOf("Keylen" to listOf("256"), "Tag" to listOf("aa", "bb")))
        }

        assertEquals("nist-cavp/example.rsp: none of the 3 test cases has Keylen = 256 and Tag = aa or bb", error.message)
    }

    @Test
    fun `fails when the file has no test case`() {
        val error = assertThrows(GradleException::class.java) {
            readVectors(VectorRequest("nist-cavp/empty.rsp", VectorFormat.RSP), "# CAVS 14.0\r\n\r\n[Keylen = 128]\r\n")
        }

        assertEquals("nist-cavp/empty.rsp: the file has no test case", error.message)
    }
}
