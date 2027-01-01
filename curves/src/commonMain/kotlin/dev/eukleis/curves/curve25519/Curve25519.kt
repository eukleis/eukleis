package dev.eukleis.curves.curve25519

import dev.eukleis.core.hexToBytes
import dev.eukleis.curves.edwards.multiplyBase
import dev.eukleis.curves.montgomery.MontgomeryCurve

/** Curve25519: v² = u³ + 486662·u² + u. Its order is 8 times a prime, and the one of its twist is 4 times a prime. */
internal object Curve25519 : MontgomeryCurve<FieldElement>("X25519", a24 = 121665, scalarBits = 255) {
    // 0 has the order 2. 1 and p - 1 have the order 4, one of them on the twist. The last two have
    // the order 8.
    override val lowOrderU = listOf(
        element("0000000000000000000000000000000000000000000000000000000000000000"),
        element("0000000000000000000000000000000000000000000000000000000000000001"),
        element("7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffec"),
        element("00b8495f16056286fdb1329ceb8d09da6ac49ff1fae35616aeb8413b7c7aebe0"),
        element("57119fd0dd4e22d8868e1c58c45c44045bef839c55b1d0b1248c50a3bc959c5f"),
    )

    override fun newFieldElement() = FieldElement()

    override fun decodeU(bytes: ByteArray): FieldElement {
        val number = bytes.reversedArray()
        // A number of 255 bits. RFC 7748 ignores the highest bit, and accepts a number of p or more.
        number[0] = (number[0].toInt() and 0x7f).toByte()
        return FieldElement.fromBytesReduced(number)
    }

    override fun clamp(scalar: ByteArray) {
        scalar[0] = (scalar[0].toInt() and 0xf8).toByte()
        scalar[31] = (scalar[31].toInt() and 0x7f or 0x40).toByte()
    }

    /** It uses the table of [Edwards25519]. The base point there is the one with u = 9 here. */
    override fun multiplyBase(scalar: ByteArray): FieldElement {
        val point = Edwards25519.multiplyBase(scalar)
        // u = (1 + y)/(1 - y), where y is point.y/point.z. Only the identity has y = 1. The point is
        // another one, because the scalar is 8·m for an m from 1 to n - 1, where n is the order of B.
        val u = newFieldElement()
        u.setToSum(point.z, point.y)
        val divisor = newFieldElement()
        divisor.setToDifference(point.z, point.y)
        divisor.setToInverse(divisor)
        u.setToProduct(u, divisor)
        divisor.clear()
        point.clear()
        return u
    }

    private fun element(hex: String): FieldElement = checkNotNull(FieldElement.fromBytes(hexToBytes(hex)))
}
