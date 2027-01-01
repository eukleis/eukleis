package dev.eukleis.curves.curve25519

import dev.eukleis.curves.modular.ModularIntegerTest
import dev.eukleis.curves.modularNumbers
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FieldElementTest : ModularIntegerTest<FieldElement>("curve25519 p") {
    override fun zero() = FieldElement()

    override fun fromBytes(bytes: ByteArray, offset: Int) = FieldElement.fromBytes(bytes, offset)

    @Test
    fun anyNumberOf32BytesCanBeReduced() {
        modularNumbers.forEachCaseOfModulus { case ->
            val element = FieldElement.fromBytesReduced(case.bytes("number"))

            assertEquals(case["reduced"], hexOf(element))
            assertLimbsInBounds(element)
        }
    }
}
