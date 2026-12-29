package dev.eukleis.curves.secp256k1

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.Secp256k1
import dev.eukleis.curves.schnorrSignatures
import dev.eukleis.curves.secp256k1Keys
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SchnorrTest {
    // Nobody can make the computation fail from outside, so a wrong public key stands for an error
    // in it. The signature is wrong then. Two signatures of one message, a right one and a wrong
    // one, can give the private key away.
    @Test
    fun aSignatureThatIsNotValidIsNotReturned() {
        for (case in schnorrSignatures.cases.take(12)) {
            val privateKey = case.bytes("d")
            fun sign(publicKey: ByteArray) = signSchnorr(privateKey, publicKey, case.bytes("message"), case.bytes("auxRand"))

            val publicKey = Secp256k1.PrivateKey.fromBytes(privateKey).publicKey
            assertEquals(case["signature"], bytesToHex(sign(publicKey.toBytes(compressed = false))))

            // The point with the same x and the other y
            val negative = publicKey.toBytes().also { it[0] = (it[0].toInt() xor 1).toByte() }
            // The point whose x is 1 belongs to none of the private keys.
            val other = hex("02" + secp256k1Keys.pointWithSmallX.first)
            for (wrong in listOf(negative, other)) {
                val failure = assertFailsWith<IllegalStateException> { sign(wrong) }
                assertEquals("the new signature is not valid, so its computation went wrong", failure.message)
            }
        }
    }
}
