package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.ModularIntegerTest
import dev.eukleis.curves.modularNumbers
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FieldElementTest : ModularIntegerTest<FieldElement>("secp256k1 p") {
    override fun zero() = FieldElement()

    override fun fromBytes(bytes: ByteArray, offset: Int) = FieldElement.fromBytes(bytes, offset)

    @Test
    fun squareRootsMatch() {
        modularNumbers.forEachCaseOfModulus(::isBelowModulus) { case ->
            val a = number(case, "number")
            val root = zero()

            assertEquals(if (case["root"] == "none") 0 else 1, root.setToSquareRoot(a), "has a root")
            assertLimbsInBounds(root)
            if (case["root"] != "none") assertEquals(case["root"], hexOf(root))
            assertEquals(case["number"], hexOf(a), "the operand")
        }
    }
}
