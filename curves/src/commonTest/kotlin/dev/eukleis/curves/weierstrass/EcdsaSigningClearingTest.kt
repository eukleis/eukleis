package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.secp256k1.Curve
import dev.eukleis.curves.secp256k1.FieldElement
import dev.eukleis.curves.secp256k1.Scalar
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EcdsaSigningClearingTest {
    @Test
    fun signDigestLeavesOnlyWhatTheSignatureTells() {
        val curve = RecordingCurve()
        val digest = ByteArray(32) { 1 }
        fun sign(key: ByteArray) = curve.signDigest(key, digest, extraEntropy = null).compact

        val signature = sign(hex(RecordingCurve.FIRST_KEY))
        val left = curve.numbersThatDependOnTheKey { sign(it) }

        val (r, s) = bytesToHex(signature).chunked(64)
        // Signing computes both s and -s, and the point of the nonce, whose x is r.
        val negativeOfS = Scalar().also { it.setToNegation(checkNotNull(Scalar.fromBytes(hex(s)))) }
        val point = checkNotNull(Curve.pointWithX(checkNotNull(FieldElement.fromBytes(hex(r))), isOdd = 0))
        val negativeOfY = FieldElement().also { it.setToNegation(point.y) }
        val public = listOf(negativeOfS, point.y, negativeOfY).map { bytesToHex(it.toBytes()) } + r + s

        assertEquals(emptyList(), left - public.toSet())
        assertTrue(r in left, "the numbers of the signature")
    }
}
