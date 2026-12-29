package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.ModularIntegerJdkCrossCheckTest
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FieldElementJdkCrossCheckTest : ModularIntegerJdkCrossCheckTest<FieldElement>(
    BigInteger("fffffffffffffffffffffffffffffffffffffffffffffffffffffffefffffc2f", 16),
    shift = 0,
) {
    override fun zero() = FieldElement()

    override fun fromBytes(bytes: ByteArray) = FieldElement.fromBytes(bytes)

    @Test
    fun squareRootsOfAnyLimbsMatch() {
        val root = zero()

        repeat(2_000) {
            val a = withRandomLimbs()
            val x = valueOf(a)

            assertEquals(if (isSquare(x)) 1 else 0, root.setToSquareRoot(a), text(a))
            if (isSquare(x)) {
                val y = valueOf(root)
                assertEquals(x, (y * y).mod(modulus), text(a))
                assertEquals(true, isSquare(y), "the root of ${text(a)} is a square itself")
            }
        }
    }

    /** Euler's criterion: x^((p-1)/2) is p-1 exactly when x has no square root. */
    private fun isSquare(x: BigInteger): Boolean =
        x.modPow(modulus.shiftRight(1), modulus) != modulus - BigInteger.ONE
}
