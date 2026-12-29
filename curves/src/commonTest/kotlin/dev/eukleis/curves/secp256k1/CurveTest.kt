package dev.eukleis.curves.secp256k1

import dev.eukleis.curves.bip340
import dev.eukleis.curves.weierstrass.WeierstrassCurveTest
import kotlin.test.Test

internal class CurveTest : WeierstrassCurveTest<FieldElement, Scalar>("secp256k1", Curve) {
    override fun fieldElement(bytes: ByteArray) = checkNotNull(FieldElement.fromBytes(bytes))

    override fun scalar(bytes: ByteArray) = checkNotNull(Scalar.fromBytes(bytes))

    // A public key of BIP-340 is x of the point.
    @Test
    fun thePublicKeysOfBip340Match() {
        bip340.forEachCase({ it["secret key"].isNotEmpty() }) { case ->
            assertBaseMultiple(case["public key"].lowercase(), case.bytes("secret key"))
        }
    }
}
