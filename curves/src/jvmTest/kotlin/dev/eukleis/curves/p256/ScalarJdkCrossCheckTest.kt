package dev.eukleis.curves.p256

import dev.eukleis.curves.modular.ModularIntegerJdkCrossCheckTest

internal class ScalarJdkCrossCheckTest : ModularIntegerJdkCrossCheckTest<Scalar>(jdkP256.n) {
    override fun zero() = Scalar()

    override fun fromBytes(bytes: ByteArray) = Scalar.fromBytes(bytes)
}
