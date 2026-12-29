package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.ModularIntegerTest
import dev.eukleis.curves.modularNumbers
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ScalarTest : ModularIntegerTest<Scalar>("secp256k1 n") {
    override fun zero() = Scalar()

    override fun fromBytes(bytes: ByteArray, offset: Int) = Scalar.fromBytes(bytes, offset)

    @Test
    fun anyNumberOf32BytesCanBeReduced() {
        modularNumbers.forEachCaseOfModulus { case ->
            val scalar = Scalar.fromBytesReduced(case.bytes("number"))

            assertEquals(case["reduced"], hexOf(scalar))
            assertLimbsInBounds(scalar)
        }
    }
}
