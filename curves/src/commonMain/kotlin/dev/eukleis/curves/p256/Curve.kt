package dev.eukleis.curves.p256

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.weierstrass.PointArithmetic
import dev.eukleis.curves.weierstrass.WeierstrassCurve

/** P-256: y² = x³ - 3x + b */
internal object Curve : WeierstrassCurve<FieldElement, Scalar>("P-256", requiresLowS = false) {
    /** -3 */
    override val a = element("ffffffff00000001000000000000000000000000fffffffffffffffffffffffc")
    override val b = element("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b")
    override val baseX = element("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296")
    override val baseY = element("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5")
    override val order = element("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551")

    override fun newFieldElement() = FieldElement()

    override fun fieldElementFromBytes(bytes: ByteArray, offset: Int) = FieldElement.fromBytes(bytes, offset)

    override fun setToSquareRoot(result: FieldElement, number: FieldElement) = result.setToSquareRoot(number)

    override fun newScalar() = Scalar()

    override fun scalarFromBytes(bytes: ByteArray, offset: Int) = Scalar.fromBytes(bytes, offset)

    override fun scalarFromBytesReduced(bytes: ByteArray) = Scalar.fromBytesReduced(bytes)

    override fun newArithmetic(): PointArithmetic<FieldElement> = Arithmetic()

    private fun element(hex: String): FieldElement = checkNotNull(FieldElement.fromBytes(hexToBytes(hex)))

    /** a is -3. */
    private class Arithmetic : PointArithmetic<FieldElement>(::FieldElement) {
        // u = 3(b·zz - xz), v = 3(b·xz - xx - 3zz), w = 3(xx - zz)
        override fun setTerms() {
            u.setToProduct(b, zz)
            u.setToDifference(u, xz)
            u.setToMultiple(u, 3)

            v.setToProduct(b, xz)
            v.setToDifference(v, xx)
            temporary.setToMultiple(zz, 3)
            v.setToDifference(v, temporary)
            v.setToMultiple(v, 3)

            w.setToDifference(xx, zz)
            w.setToMultiple(w, 3)
        }
    }
}
