package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReadCsvVectorsTest {
    private fun read(text: String, idColumn: String? = null): ParsedVectors =
        readVectors(VectorRequest("bip-340/example.csv", VectorFormat.CSV, idColumn = idColumn), text)

    @Test
    fun `names each field after its column and each case after the id column`() {
        val vectors = read(
            "index,secret key,result,comment\r\n" +
                "0,0B,TRUE,\r\n" +
                "1,,FALSE,\"has_even_y(P), or \"\"x\"\"\r\nover two lines\"\r\n" +
                "\r\n",
            idColumn = "index",
        )

        assertEquals(
            listOf(
                ParsedGroup(
                    emptyMap(),
                    listOf(
                        ParsedCase("index 0", mapOf("index" to "0", "secret key" to "0B", "result" to "TRUE", "comment" to "")),
                        ParsedCase(
                            "index 1",
                            mapOf(
                                "index" to "1",
                                "secret key" to "",
                                "result" to "FALSE",
                                "comment" to "has_even_y(P), or \"x\"\r\nover two lines",
                            ),
                        ),
                    ),
                ),
            ),
            vectors.groups,
        )
    }

    @Test
    fun `names each case after its line when there is no id column`() {
        val vectors = read("a,b\n1,2\n\n3,4\n")

        assertEquals(
            listOf(
                ParsedGroup(
                    emptyMap(),
                    listOf(
                        ParsedCase("line 2", mapOf("a" to "1", "b" to "2")),
                        ParsedCase("line 4", mapOf("a" to "3", "b" to "4")),
                    ),
                ),
            ),
            vectors.groups,
        )
    }

    @Test
    fun `rejects a row with more or fewer fields than the header`() {
        val fewer = assertThrows(GradleException::class.java) { read("a,b\n1,2\n3\n") }
        val more = assertThrows(GradleException::class.java) { read("a,b\n1,2,3\n") }

        assertEquals("bip-340/example.csv: line 3 has 1 fields, but the header has 2", fewer.message)
        assertEquals("bip-340/example.csv: line 2 has 3 fields, but the header has 2", more.message)
    }

    @Test
    fun `rejects a header that names two columns alike`() {
        val error = assertThrows(GradleException::class.java) { read("a,b,a\n1,2,3\n") }

        assertEquals("bip-340/example.csv: the header has two columns named \"a\"", error.message)
    }

    @Test
    fun `rejects a quote that never closes, and names the line where it opens`() {
        // The row starts on line 2, and its second field opens the quote on line 3.
        val error = assertThrows(GradleException::class.java) { read("a,b\n\"1\n2\",\"3\n4,5\n") }

        assertEquals("bip-340/example.csv: line 3 opens a quote that never closes", error.message)
    }

    @Test
    fun `counts the lines inside a quoted field when it names the next case`() {
        val vectors = read("a,b\n\"first\nsecond\",1\n2,3\n")

        assertEquals(listOf("line 2", "line 4"), vectors.groups.single().cases.map { it.id })
    }

    @Test
    fun `reads a row that is only an empty quoted field as a case`() {
        val vectors = read("a\n\"\"\n\nx\n")

        assertEquals(
            listOf(ParsedCase("line 2", mapOf("a" to "")), ParsedCase("line 4", mapOf("a" to "x"))),
            vectors.groups.single().cases,
        )
    }

    @Test
    fun `rejects a carriage return that no line feed follows`() {
        val error = assertThrows(GradleException::class.java) { read("a,b\r\n1\r2,3\r\n") }

        assertEquals("bip-340/example.csv: line 2 has a carriage return that no line feed follows", error.message)
    }

    @Test
    fun `rejects a quote in a field that does not start with one`() {
        val error = assertThrows(GradleException::class.java) { read("a,b\n1,2\n3,the \"x\" value\n") }

        assertEquals("bip-340/example.csv: line 3 has a quote in a field that does not start with a quote", error.message)
    }

    @Test
    fun `rejects text after the closing quote of a field`() {
        val error = assertThrows(GradleException::class.java) { read("a,b\n\"1\"x,2\n") }

        assertEquals("bip-340/example.csv: line 2 has text after the closing quote of a field", error.message)
    }

    @Test
    fun `rejects an id column that the header lacks`() {
        val error = assertThrows(GradleException::class.java) { read("a,b\n1,2\n", idColumn = "index") }

        assertEquals("bip-340/example.csv: the header has no column \"index\"", error.message)
    }

    @Test
    fun `rejects two cases with the same id`() {
        val error = assertThrows(GradleException::class.java) { read("index,b\n7,1\n8,2\n7,3\n", idColumn = "index") }

        assertEquals("bip-340/example.csv: two test cases have the id \"index 7\"", error.message)
    }
}
