package dev.eukleis.curves.curve25519

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.edwards.EdwardsCurve

/**
 * The curve edwards25519 of Ed25519: -x² + y² = 1 + d·x²·y², with d = -121665/121666. Its points are
 * those of [Curve25519] in other coordinates, and y is (u - 1)/(u + 1).
 */
internal object Edwards25519 : EdwardsCurve<FieldElement>("Ed25519", Scalars) {
    override val d = element("52036cee2b6ffe738cc740797779e89800700a4d4141d8ab75eb4dca135978a3")

    override val baseX = element("216936d3cd6e53fec0a4e231fdd6dc5c692cc7609525a7b2c9562d608f25d51a")

    /** 4/5 */
    override val baseY = element("6666666666666666666666666666666666666666666666666666666666666658")

    override fun newFieldElement() = FieldElement()

    override fun fieldElementFromBytes(bytes: ByteArray) = FieldElement.fromBytes(bytes)

    override fun fieldElementFromBytesReduced(bytes: ByteArray) = FieldElement.fromBytesReduced(bytes)

    override fun setToRootOfRatio(result: FieldElement, numerator: FieldElement, denominator: FieldElement): Int =
        result.setToRootOfRatio(numerator, denominator)

    // X25519 fixes the same bits.
    override fun clamp(scalar: ByteArray) = Curve25519.clamp(scalar)

    private fun element(hex: String): FieldElement = checkNotNull(FieldElement.fromBytes(hexToBytes(hex)))
}
