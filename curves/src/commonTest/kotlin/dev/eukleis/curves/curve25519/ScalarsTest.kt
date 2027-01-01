package dev.eukleis.curves.curve25519

import dev.eukleis.core.bytesToHex
import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.edwardsScalars
import kotlin.test.Test
import kotlin.test.assertEquals

/** The expected values come from Python: `src/commonTest/vectors/edwards.py` writes them. */
class ScalarsTest {
    @Test
    fun remaindersMatch() {
        edwardsScalars.forEachCase({ it["operation"] == "remainder" }) { case ->
            val number = case.bytes("a")

            assertEquals(case["result"], bytesToHex(Scalars.remainder(number)))
            assertEquals(case["a"], bytesToHex(number), "the number")
        }
    }

    @Test
    fun productsWithASummandMatch() {
        edwardsScalars.forEachCase({ it["operation"] == "product" }) { case ->
            val (a, b, c) = listOf("a", "b", "c").map { case.bytes(it) }

            assertEquals(case["result"], bytesToHex(Scalars.multiplyAndAdd(a, b, c)))
            assertEquals(listOf(case["a"], case["b"], case["c"]), listOf(a, b, c).map { bytesToHex(it) }, "the operands")
        }
    }

    @Test
    fun onlyNumbersBelowTheOrderAreScalars() {
        val below = listOf("0".repeat(64), "10${"0".repeat(62)}", "1000000000000000000000000000000014def9dea2f79cd65812631a5cf5d3ec")
        val notBelow = listOf("1000000000000000000000000000000014def9dea2f79cd65812631a5cf5d3ed", "11${"0".repeat(62)}", "f".repeat(64))

        assertEquals(below.map { true }, below.map { Scalars.isBelowOrder(hexToBytes(it)) })
        assertEquals(notBelow.map { false }, notBelow.map { Scalars.isBelowOrder(hexToBytes(it)) })
    }
}
