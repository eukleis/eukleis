package dev.eukleis.curves.secp256k1

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.bip340
import dev.eukleis.curves.secp256k1EcdhWycheproof
import dev.eukleis.curves.weierstrass.WeierstrassCurveTest
import dev.eukleis.curves.weierstrass.multiply
import kotlin.test.Test
import kotlin.test.assertEquals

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

    // The shared secret is x of the product of the private key and the public key.
    @Test
    fun theSharedSecretsOfWycheproofMatch() {
        secp256k1EcdhWycheproof.forEachCase { case ->
            // The valid public keys are all in one encoding, which ends with x and y.
            val publicKey = point(case["public"].takeLast(128))
            // A private key has 1 to 33 bytes in the file, some of them zeros in front.
            val privateKey = scalar((ByteArray(32) + case.bytes("private")).takeLast(32).toByteArray())
            val product = curve.multiply(privateKey, publicKey)

            assertEquals(1, product.normalize())
            assertEquals(case["shared"], bytesToHex(product.x.toBytes()))
        }
    }
}
