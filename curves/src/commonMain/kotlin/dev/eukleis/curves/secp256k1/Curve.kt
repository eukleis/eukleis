package dev.eukleis.curves.secp256k1

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.weierstrass.Point
import dev.eukleis.curves.weierstrass.PointArithmetic
import dev.eukleis.curves.weierstrass.WeierstrassCurve

/** secp256k1: y² = x³ + 7 */
internal object Curve : WeierstrassCurve<FieldElement, Scalar>("secp256k1", requiresLowS = true) {
    override val a = FieldElement()
    override val b = element("0000000000000000000000000000000000000000000000000000000000000007")
    override val baseX = element("79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798")
    override val baseY = element("483ada7726a3c4655da4fbfc0e1108a8fd17b448a68554199c47d08ffb10d4b8")
    override val order = element("fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141")

    override fun newFieldElement() = FieldElement()

    override fun fieldElementFromBytes(bytes: ByteArray, offset: Int) = FieldElement.fromBytes(bytes, offset)

    override fun setToSquareRoot(result: FieldElement, number: FieldElement) = result.setToSquareRoot(number)

    override fun newScalar() = Scalar()

    override fun scalarFromBytes(bytes: ByteArray, offset: Int) = Scalar.fromBytes(bytes, offset)

    override fun scalarFromBytesReduced(bytes: ByteArray) = Scalar.fromBytesReduced(bytes)

    override fun newArithmetic(): PointArithmetic<FieldElement> = Arithmetic()

    private fun element(hex: String): FieldElement = checkNotNull(FieldElement.fromBytes(hexToBytes(hex)))

    /** a is 0, and 3b is 21. */
    private class Arithmetic : PointArithmetic<FieldElement>(::FieldElement) {
        // u = 21zz, v = 21xz, w = 3xx
        override fun setTerms() {
            setTo21Times(u, zz)
            setTo21Times(v, xz)
            w.setToMultiple(xx, 3)
        }

        /**
         * The formulas for a = 0 in the same paper, with 8 products and squares in place of 11:
         *
         * - x = 2xy·(yy - 3u)
         * - y = (yy - 3u)·(yy + u) + 8yy·u
         * - z = 8yy·yz
         */
        override fun double(result: Point<FieldElement>, p: Point<FieldElement>) {
            yy.setToSquare(p.y)
            zz.setToSquare(p.z)
            xy.setToProduct(p.x, p.y)
            yz.setToProduct(p.y, p.z)
            setTo21Times(u, zz)

            plus.setToSum(yy, u)
            temporary.setToMultiple(u, 3)
            minus.setToDifference(yy, temporary)
            yy.setToMultiple(yy, 4)
            yy.setToMultiple(yy, 2)

            result.x.setToProduct(xy, minus)
            result.x.setToMultiple(result.x, 2)
            result.y.setToProduct(minus, plus)
            temporary.setToProduct(yy, u)
            result.y.setToSum(result.y, temporary)
            result.z.setToProduct(yy, yz)
        }

        private fun setTo21Times(result: FieldElement, number: FieldElement) {
            // 21 = 4·(4 + 1) + 1
            result.setToMultiple(number, 4)
            result.setToSum(result, number)
            result.setToMultiple(result, 4)
            result.setToSum(result, number)
        }
    }
}
