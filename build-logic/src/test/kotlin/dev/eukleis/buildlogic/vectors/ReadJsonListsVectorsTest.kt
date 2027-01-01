package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReadJsonListsVectorsTest {
    private fun read(text: String, where: Map<String, List<String>> = emptyMap()): ParsedVectors =
        readVectors(VectorRequest("tiny-secp256k1/example.json", VectorFormat.JSON_LISTS, where), text)

    private val example = """
        {
          "valid": [
            {"d": "01", "m": "aa", "description": "one, two"},
            {"d": "02", "m": "bb"}
          ],
          "invalid": {
            "sign": [{"d": "00", "strict": true}],
            "verify": [{"Q": {"x": "05"}, "flags": ["a", "b"]}],
            "recover": {"id": [{"d": "03"}]}
          }
        }
    """

    @Test
    fun `turns each list into a group and its objects into cases`() {
        // Sets, because the groups have no fixed order.
        assertEquals(
            setOf(
                ParsedGroup(
                    mapOf("list" to "valid"),
                    listOf(
                        ParsedCase("valid[0]", mapOf("d" to "01", "m" to "aa", "description" to "one, two")),
                        ParsedCase("valid[1]", mapOf("d" to "02", "m" to "bb")),
                    ),
                ),
                ParsedGroup(
                    mapOf("list" to "invalid.sign"),
                    listOf(ParsedCase("invalid.sign[0]", mapOf("d" to "00", "strict" to "true"))),
                ),
                ParsedGroup(
                    mapOf("list" to "invalid.verify"),
                    listOf(ParsedCase("invalid.verify[0]", mapOf("Q.x" to "05", "flags" to "a,b"), lists = setOf("flags"))),
                ),
                ParsedGroup(
                    mapOf("list" to "invalid.recover.id"),
                    listOf(ParsedCase("invalid.recover.id[0]", mapOf("d" to "03"))),
                ),
            ),
            read(example).groups.toSet(),
        )
    }

    @Test
    fun `a condition can choose a list by its name`() {
        val vectors = read(example, mapOf("list" to listOf("invalid.sign")))

        assertEquals(listOf("invalid.sign[0]"), vectors.groups.flatMap { group -> group.cases.map { it.id } })
    }

    @Test
    fun `a file that is one list has one group with an empty name`() {
        assertEquals(
            listOf(
                ParsedGroup(
                    mapOf("list" to ""),
                    listOf(ParsedCase("[0]", mapOf("d" to "01")), ParsedCase("[1]", mapOf("d" to "02"))),
                ),
            ),
            read("""[{"d": "01"}, {"d": "02"}]""").groups,
        )
    }

    @Test
    fun `a member that is null is not there`() {
        val case = read("""[{"d": "01", "flags": null}]""").groups.single().cases.single()

        assertEquals(ParsedCase("[0]", mapOf("d" to "01")), case)
    }

    // Leaving such a value out would drop a test case without a word.
    @Test
    fun `rejects a value that is in no list of objects`() {
        val number = assertThrows(GradleException::class.java) { read("""{"valid": [{"d": "01"}], "version": 2}""") }
        val element = assertThrows(GradleException::class.java) { read("""{"valid": [{"d": "01"}, "02"]}""") }
        val elementOfFile = assertThrows(GradleException::class.java) { read("""[{"d": "01"}, null]""") }

        assertEquals("tiny-secp256k1/example.json: \"version\" is not a JSON list or a JSON object", number.message)
        assertEquals("tiny-secp256k1/example.json: valid[1] is not a JSON object", element.message)
        assertEquals("tiny-secp256k1/example.json: [1] is not a JSON object", elementOfFile.message)
    }

    @Test
    fun `rejects a case with a member named list`() {
        val error = assertThrows(GradleException::class.java) { read("""{"valid": [{"list": "01"}]}""") }

        assertEquals("tiny-secp256k1/example.json: valid[0] has a member \"list\", which is the name of its list here", error.message)
    }

    @Test
    fun `rejects an empty file`() {
        val error = assertThrows(GradleException::class.java) { read("") }

        assertEquals("tiny-secp256k1/example.json: not valid JSON: the file is empty", error.message)
    }
}
