package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.secp256k1.Curve
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

class PrivateKeysClearingTest {
    private val curve = RecordingCurve()

    @Test
    fun requirePrivateKeyLeavesNoNumber() {
        assertEquals(emptyList(), curve.numbersThatDependOnTheKey { curve.requirePrivateKey(it) })
    }

    @Test
    fun publicKeyOfLeavesOnlyThePublicKey() {
        val publicKey = bytesToHex(Curve.publicKeyOf(hex(RecordingCurve.FIRST_KEY)))
        val coordinates = publicKey.drop(2).chunked(64)

        assertEquals(coordinates.sorted(), curve.numbersThatDependOnTheKey { curve.publicKeyOf(it) }.sorted())
    }

    @Test
    fun sharedSecretLeavesNoNumber() {
        val peer = Curve.publicKeyOf(ByteArray(32) { 5 })

        assertEquals(emptyList(), curve.numbersThatDependOnTheKey { curve.sharedSecret(it, peer) })
    }
}
