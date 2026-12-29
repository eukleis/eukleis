package dev.eukleis.curves.p256

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.nistP256KeyPairs
import dev.eukleis.curves.weierstrass.WeierstrassCurveTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class CurveTest : WeierstrassCurveTest<FieldElement, Scalar>("p256", Curve) {
    override fun fieldElement(bytes: ByteArray) = checkNotNull(FieldElement.fromBytes(bytes))

    override fun scalar(bytes: ByteArray) = checkNotNull(Scalar.fromBytes(bytes))

    // Each curve of the file also has a line "N = 10", which counts as a case without a key pair.
    @Test
    fun thePublicKeysOfNistMatch() {
        nistP256KeyPairs.forEachCase({ "d" in it }) { case ->
            val publicKey = assertBaseMultiple(case["Qx"], case.bytes("d"))
            assertEquals(case["Qy"], bytesToHex(publicKey.y.toBytes()))
        }
    }
}
