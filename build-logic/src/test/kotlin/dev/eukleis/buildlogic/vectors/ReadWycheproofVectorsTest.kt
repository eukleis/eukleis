package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadWycheproofVectorsTest {
    private fun read(text: String): ParsedVectors =
        readVectors(VectorRequest("wycheproof/example.json", VectorFormat.WYCHEPROOF), text)

    @Test
    fun `turns test groups into parameters and tests into fields`() {
        val vectors = read(
            """
            {
              "algorithm": "ECDSA",
              "numberOfTests": 3,
              "header": ["not part of any test"],
              "notes": {"EdgeCase": {"bugType": "EDGE_CASE"}},
              "testGroups": [
                {
                  "type": "EcdsaVerify",
                  "keySize": 256,
                  "publicKey": {"curve": "secp256k1", "wx": "00aa"},
                  "tests": [
                    {"tcId": 1, "comment": "a \"quoted\" comment", "flags": ["Valid", "EdgeCase"], "msg": "", "result": "valid"},
                    {"tcId": 2, "comment": "", "flags": [], "msg": "00", "result": "invalid"}
                  ]
                },
                {
                  "type": "EcdsaVerify",
                  "keySize": 384,
                  "tests": [{"tcId": 3, "msg": "01", "result": "acceptable"}]
                }
              ]
            }
            """,
        )

        assertEquals(
            listOf(
                ParsedGroup(
                    mapOf("type" to "EcdsaVerify", "keySize" to "256", "publicKey.curve" to "secp256k1", "publicKey.wx" to "00aa"),
                    listOf(
                        ParsedCase(
                            "tcId 1",
                            mapOf("comment" to "a \"quoted\" comment", "flags" to "Valid,EdgeCase", "msg" to "", "result" to "valid"),
                            lists = setOf("flags"),
                        ),
                        ParsedCase(
                            "tcId 2",
                            mapOf("comment" to "", "flags" to "", "msg" to "00", "result" to "invalid"),
                            lists = setOf("flags"),
                        ),
                    ),
                ),
                ParsedGroup(
                    mapOf("type" to "EcdsaVerify", "keySize" to "384"),
                    listOf(ParsedCase("tcId 3", mapOf("msg" to "01", "result" to "acceptable"))),
                ),
            ),
            vectors.groups,
        )
    }

    @Test
    fun `rejects a file whose test count differs from numberOfTests`() {
        val error = assertThrows(GradleException::class.java) {
            read("""{"numberOfTests": 5, "testGroups": [{"tests": [{"tcId": 1, "msg": "00"}]}]}""")
        }

        assertEquals("wycheproof/example.json: numberOfTests is 5, but the file has 1 test cases", error.message)
    }

    @Test
    fun `rejects a value that has no text form`() {
        val error = assertThrows(GradleException::class.java) {
            read("""{"numberOfTests": 1, "testGroups": [{"tests": [{"tcId": 1, "msg": null}]}]}""")
        }

        assertEquals("wycheproof/example.json: \"msg\" is null", error.message)
    }

    @Test
    fun `rejects a list that holds a list`() {
        val error = assertThrows(GradleException::class.java) {
            read("""{"numberOfTests": 1, "testGroups": [{"tests": [{"tcId": 1, "flags": [["EdgeCase"]]}]}]}""")
        }

        assertEquals("wycheproof/example.json: \"flags\" holds a list or an object inside a list", error.message)
    }

    @Test
    fun `rejects a list element that would not read back as one element`() {
        val comma = assertThrows(GradleException::class.java) {
            read("""{"testGroups": [{"tests": [{"tcId": 1, "flags": ["Edge,Case"]}]}]}""")
        }
        val empty = assertThrows(GradleException::class.java) {
            read("""{"testGroups": [{"tests": [{"tcId": 1, "flags": ["EdgeCase", ""]}]}]}""")
        }

        assertEquals("wycheproof/example.json: \"flags\" holds the list element \"Edge,Case\", which is empty or has a comma", comma.message)
        assertEquals("wycheproof/example.json: \"flags\" holds the list element \"\", which is empty or has a comma", empty.message)
    }

    @Test
    fun `keeps an integer of any size digit for digit`() {
        val vectors = read(
            """{"testGroups": [{"order": 18446744073709551616, "tests": [{"tcId": 1, "big": 9223372036854775808, "small": -7}]}]}""",
        )

        assertEquals(mapOf("order" to "18446744073709551616"), vectors.groups.single().params)
        assertEquals(mapOf("big" to "9223372036854775808", "small" to "-7"), vectors.groups.single().cases.single().fields)
    }

    @Test
    fun `rejects an empty file`() {
        val error = assertThrows(GradleException::class.java) { read("") }

        assertEquals("wycheproof/example.json: not valid JSON: the file is empty", error.message)
    }

    @Test
    fun `rejects a file without a list of test groups`() {
        val error = assertThrows(GradleException::class.java) { read("""{"numberOfTests": 0}""") }

        assertEquals("wycheproof/example.json: \"testGroups\" is not a JSON list", error.message)
    }

    @Test
    fun `rejects a test group that is not an object`() {
        val error = assertThrows(GradleException::class.java) { read("""{"testGroups": [7]}""") }

        assertEquals("wycheproof/example.json: a test group is not a JSON object", error.message)
    }

    @Test
    fun `rejects text that is not JSON`() {
        val error = assertThrows(GradleException::class.java) { read("""{"testGroups": [""") }

        assertTrue(error.message, error.message!!.startsWith("wycheproof/example.json: not valid JSON: "))
    }
}
