package dev.eukleis.curves.curve25519

import dev.eukleis.curves.modular.ModularIntegerJdkCrossCheckTest
import java.math.BigInteger

internal class FieldElementJdkCrossCheckTest : ModularIntegerJdkCrossCheckTest<FieldElement>(
    BigInteger("7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffed", 16),
    shift = 0,
) {
    override fun zero() = FieldElement()

    override fun fromBytes(bytes: ByteArray) = FieldElement.fromBytes(bytes)
}
