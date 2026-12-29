package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.modular.ModularIntegerJdkCrossCheckTest
import java.math.BigInteger

internal class ScalarJdkCrossCheckTest : ModularIntegerJdkCrossCheckTest<Scalar>(
    BigInteger("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141", 16),
) {
    override fun zero() = Scalar()

    override fun fromBytes(bytes: ByteArray) = Scalar.fromBytes(bytes)
}
