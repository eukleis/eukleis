package dev.eukleis.curves.curve25519

import dev.eukleis.curves.modular.ModularIntegerJdkCrossCheckTest
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FieldElementJdkCrossCheckTest : ModularIntegerJdkCrossCheckTest<FieldElement>(
    BigInteger("7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffed", 16),
    shift = 0,
) {
    override fun zero() = FieldElement()

    override fun fromBytes(bytes: ByteArray) = FieldElement.fromBytes(bytes)

    @Test
    fun rootsOfRatiosOfAnyLimbsMatch() {
        val result = zero()
        var roots = 0

        repeat(5_000) {
            val u = withRandomLimbs()
            val v = withRandomLimbs()
            if (valueOf(v).signum() == 0) return@repeat
            val ratio = (valueOf(u) * valueOf(v).modInverse(modulus)).mod(modulus)
            // Euler's criterion
            val isSquare = ratio.modPow((modulus - BigInteger.ONE) / BigInteger.TWO, modulus) <= BigInteger.ONE

            val text = "${text(u)}/${text(v)}"
            assertEquals(if (isSquare) 1 else 0, result.setToRootOfRatio(u, v), "whether $text is a square")
            if (isSquare) {
                roots++
                assertEquals(ratio, valueOf(result).pow(2).mod(modulus), "the square of the root of $text")
            }
        }
        assertTrue(roots in 2_000..3_500, "$roots ratios are squares")
    }
}
