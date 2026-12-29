package dev.eukleis.curves.p256

import dev.eukleis.curves.weierstrass.TextbookCurve
import dev.eukleis.curves.weierstrass.TextbookPoint
import dev.eukleis.curves.weierstrass.WeierstrassCurveJdkCrossCheckTest

internal class CurveJdkCrossCheckTest : WeierstrassCurveJdkCrossCheckTest<FieldElement, Scalar>(
    Curve,
    with(jdkP256) {
        TextbookCurve(p, curve.a, curve.b, n, TextbookPoint(generator.affineX, generator.affineY))
    },
) {
    override fun scalar(bytes: ByteArray) = checkNotNull(Scalar.fromBytes(bytes))
}
