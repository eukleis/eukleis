package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.weierstrass.TextbookCurve
import dev.eukleis.curves.weierstrass.TextbookPoint
import dev.eukleis.curves.weierstrass.WeierstrassCurveJdkCrossCheckTest
import java.math.BigInteger

// The JDK has no secp256k1 since version 16, so the numbers of the curve are here.
internal class CurveJdkCrossCheckTest : WeierstrassCurveJdkCrossCheckTest<FieldElement, Scalar>(
    Curve,
    TextbookCurve(
        p = BigInteger("fffffffffffffffffffffffffffffffffffffffffffffffffffffffefffffc2f", 16),
        a = BigInteger.ZERO,
        b = BigInteger.valueOf(7),
        n = BigInteger("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141", 16),
        base = TextbookPoint(
            BigInteger("79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798", 16),
            BigInteger("483ada7726a3c4655da4fbfc0e1108a8fd17b448a68554199c47d08ffb10d4b8", 16),
        ),
    ),
) {
    override fun scalar(bytes: ByteArray) = checkNotNull(Scalar.fromBytes(bytes))
}
