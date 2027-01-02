package dev.eukleis.buildlogic.vectors

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Checks the `vectors` folder of the repository against `vectors/SOURCES.md`.
 *
 * Gradle runs the tests of this build in its project folder, `build-logic`.
 */
class PinnedVectorsTest {
    private val folder = File("../vectors")

    /** A row of a table in SOURCES.md. [cases] is `null` where the row has `-` for the number of test cases. */
    private data class Row(val path: String, val sha256: String, val cases: Int?)

    private val listed: List<Row> =
        Regex("^\\| `([^`]+)` \\| `([0-9a-f]{64})` \\| ([0-9]+|-) \\|$", RegexOption.MULTILINE)
            .findAll(File(folder, "SOURCES.md").readText())
            .map { Row(it.groupValues[1], it.groupValues[2], it.groupValues[3].toIntOrNull()) }
            .toList()

    @Test
    fun `SOURCES_md lists every file of the folder once`() {
        val files = folder.walkTopDown()
            // Not `.DS_Store`, which Finder writes into a folder it shows and git ignores.
            .filter { it.isFile && it.name != ".DS_Store" }
            .map { it.relativeTo(folder).invariantSeparatorsPath }
            .filter { it != "SOURCES.md" }
            .toList()

        assertEquals(files.sorted(), listed.map { it.path }.sorted())
    }

    @Test
    fun `every file has the SHA-256 that SOURCES_md lists for it`() {
        val actual = listed.map { row ->
            val digest = MessageDigest.getInstance("SHA-256").digest(File(folder, row.path).readBytes())
            row.path to digest.joinToString("") { "%02x".format(it) }
        }

        assertEquals(listed.map { it.path to it.sha256 }, actual)
    }

    /**
     * Someone counted the test cases of each file without this converter and wrote the number
     * into SOURCES.md. A converter that drops or merges cases finds another number.
     */
    @Test
    fun `the converter finds the number of test cases that SOURCES_md lists for each file`() {
        fun formatOf(path: String): VectorFormat = when (path.substringAfterLast('.')) {
            "json" -> when (path.substringBefore('/')) {
                "wycheproof", "nist-acvp" -> VectorFormat.WYCHEPROOF
                else -> VectorFormat.JSON_LISTS
            }
            "rsp" -> VectorFormat.RSP
            "csv" -> VectorFormat.CSV
            else -> throw AssertionError("$path: this test knows no format for the file name. Add its extension to `formatOf`")
        }

        // `null` for a licence. Every other file has test cases, so a row cannot skip this check with `-`.
        val found = listed.map { row ->
            val cases = if (row.path.substringAfterLast('/') == "LICENSE") {
                null
            } else {
                val request = VectorRequest(row.path, formatOf(row.path))
                readVectors(request, File(folder, row.path).readText()).groups.sumOf { it.cases.size }
            }
            row.path to cases
        }

        assertEquals(listed.map { it.path to it.cases }, found)
    }

    @Test
    fun `a condition on a flag keeps every case that has the flag, also beside other flags`() {
        val path = "wycheproof/ecdsa_secp256k1_sha256_bitcoin_test.json"
        val request = VectorRequest(path, VectorFormat.WYCHEPROOF, mapOf("flags" to listOf("ArithmeticError")))

        val vectors = readVectors(request, File(folder, path).readText())

        // 69 cases have this flag alone, and 22 have it beside another flag.
        assertEquals(91, vectors.groups.sumOf { it.cases.size })
    }
}
