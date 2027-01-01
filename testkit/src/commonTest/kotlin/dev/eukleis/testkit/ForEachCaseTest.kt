package dev.eukleis.testkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Runs a test over `nist-cavp/SHA256ShortMsg.rsp`, whose first two cases are at lines 8 and 12. */
class ForEachCaseTest {
    @Test
    @Suppress("UseCheckOrError")
    fun reportsTheFileAndTheIdOfEachFailingCase() {
        val error = assertFailsWith<AssertionError> {
            sha256ShortMsg.forEachCase { case ->
                if (case["Len"] == "0") throw AssertionError("the digest of the empty message is wrong")
                if (case["Len"] == "8") throw IllegalStateException()
            }
        }

        assertEquals(
            "nist-cavp/SHA256ShortMsg.rsp: 2 of 65 test cases failed\n" +
                "  line 8: the digest of the empty message is wrong\n" +
                "  line 12: IllegalStateException",
            error.message,
        )
        assertEquals("the digest of the empty message is wrong", error.cause?.message)
    }

    @Test
    fun listsTheFirstTenFailuresAndCountsTheRest() {
        val error = assertFailsWith<AssertionError> {
            sha256ShortMsg.forEachCase { case -> throw AssertionError("Len ${case["Len"]}") }
        }

        assertEquals(
            listOf(
                "nist-cavp/SHA256ShortMsg.rsp: 65 of 65 test cases failed",
                "  line 8: Len 0",
                "  line 12: Len 8",
                "  line 16: Len 16",
                "  line 20: Len 24",
                "  line 24: Len 32",
                "  line 28: Len 40",
                "  line 32: Len 48",
                "  line 36: Len 56",
                "  line 40: Len 64",
                "  line 44: Len 72",
                "  and 55 more",
            ),
            error.message?.lines(),
        )
    }

    @Test
    fun runsOnlyTheCasesThatTheTestSelects() {
        val all = ArrayList<String>()
        val selected = ArrayList<String>()

        sha256ShortMsg.forEachCase { all += it.id }
        sha256ShortMsg.forEachCase(where = { it["Len"] == "0" || it["Len"] == "8" }) { selected += it.id }

        assertEquals(65, all.size)
        assertEquals(listOf("line 8", "line 12"), selected)
    }

    @Test
    fun countsTheFailuresAgainstTheSelectedCases() {
        val error = assertFailsWith<AssertionError> {
            sha256ShortMsg.forEachCase(where = { it["Len"] == "0" || it["Len"] == "8" }) { case ->
                if (case["Len"] == "8") throw AssertionError("the digest of one byte is wrong")
            }
        }

        assertEquals(
            "nist-cavp/SHA256ShortMsg.rsp: 1 of 2 test cases failed\n  line 12: the digest of one byte is wrong",
            error.message,
        )
    }

    @Test
    fun failsWhenTheTestSelectsNoCase() {
        val error = assertFailsWith<AssertionError> {
            sha256ShortMsg.forEachCase(where = { it["Len"] == "7" }) { }
        }

        assertEquals("nist-cavp/SHA256ShortMsg.rsp: the test selected none of the 65 test cases", error.message)
    }
}
