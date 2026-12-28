package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Decodes text as the generated code does. The text below holds one group with the parameter
 * `L=32` and one case, `line 8`, with the field `Len=0`. A script outside this repository
 * computed its checksum.
 */
class VectorFileDecodeTest {
    private val text = "F,1;G,L=32;C,line 8,Len=0"
    private val checksum = 0x8529AE96u

    @Test
    fun decodesTextThatMatchesTheNumberOfCasesAndTheChecksum() {
        val file = VectorFile.decode("example.rsp", caseCount = 1, checksum = checksum, parts = listOf({ text }))

        assertEquals(listOf("line 8"), file.cases.map { it.id })
        assertEquals(mapOf("Len" to "0"), file.cases.single().fields)
        assertEquals(mapOf("L" to "32"), file.groups.single().params)
    }

    @Test
    fun readsANameFromTheCaseBeforeTheParameterOfItsGroup() {
        // The same group, and a case that has a field `L=16` of its own.
        val file = VectorFile.decode("example.rsp", caseCount = 1, checksum = 0x912A6DDBu, parts = listOf({ "F,1;G,L=32;C,line 8,L=16" }))

        assertEquals("16", file.cases.single()["L"])
        assertEquals("32", file.groups.single().params["L"])
    }

    @Test
    fun rejectsTextWithAnotherChecksum() {
        val error = assertFailsWith<IllegalStateException> {
            VectorFile.decode("example.rsp", caseCount = 1, checksum = checksum, parts = listOf({ "F,1;G,L=32;C,line 8,Len=1" }))
        }

        assertEquals("example.rsp: the generated test vectors do not match what the build read from the file", error.message)
    }

    @Test
    fun rejectsTextWithAnotherNumberOfCases() {
        val error = assertFailsWith<IllegalStateException> {
            VectorFile.decode("example.rsp", caseCount = 2, checksum = checksum, parts = listOf({ text }))
        }

        assertEquals("example.rsp: the generated test vectors do not match what the build read from the file", error.message)
    }

    @Test
    fun rejectsTextInAnotherFormat() {
        val error = assertFailsWith<IllegalStateException> {
            VectorFile.decode("example.rsp", caseCount = 1, checksum = checksum, parts = listOf({ "F,2;G,L=32;C,line 8,Len=0" }))
        }

        assertEquals("example.rsp: the generated test vectors are in a format this testkit cannot read", error.message)
    }

    @Test
    fun rejectsARecordThatIsNeitherAGroupNorACase() {
        val error = assertFailsWith<IllegalStateException> {
            VectorFile.decode("example.rsp", caseCount = 1, checksum = checksum, parts = listOf({ "$text;X,1" }))
        }

        assertEquals("example.rsp: the generated test vectors hold an unknown record", error.message)
    }
}
