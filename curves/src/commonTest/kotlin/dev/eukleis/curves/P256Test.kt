package dev.eukleis.curves

import dev.eukleis.core.bytesToHex
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

internal class P256PrivateKeyTest : WeierstrassPrivateKeyTest<P256.PublicKey, P256.Signature>(p256Keys) {
    // The first nonce of the second file is n or more, so a signer has to go on to the next one.
    @Test
    fun theSignaturesOfRfc6979Match() {
        for (vectors in listOf(p256Rfc6979, p256Rfc6979Rejection)) {
            vectors.forEachCase { case ->
                val privateKey = P256.PrivateKey.fromBytes(case.bytes("x"))
                val signature = privateKey.sign(case["message"].encodeToByteArray())

                assertEquals("04${case["Ux"]}${case["Uy"]}", bytesToHex(privateKey.publicKey.toBytes(compressed = false)))
                assertEquals(case["r"] + case["s"], bytesToHex(signature.toCompact()))
            }
        }
    }
}

internal class P256PublicKeyTest : WeierstrassPublicKeyTest<P256.PublicKey, P256.Signature>(p256Keys) {
    // The compiler refuses such a call. An unchecked cast gets around it, and so does a raw type
    // in Java. The order of secp256k1 is larger than the one of P-256.
    @Test
    fun aSignatureWithANumberOutsideTheRangeOfP256DoesNotVerify() {
        val largest = secp256k1Keys.aroundOrder[0]
        val one = "1".padStart(64, '0')
        val publicKey = P256.PrivateKey.fromBytes(privateKeyBytes).publicKey

        for (numbers in listOf(largest + one, one + largest)) {
            @Suppress("UNCHECKED_CAST")
            val verify = publicKey as WeierstrassPublicKey<*, Secp256k1.Signature>
            assertEquals(false, verify.verify(Secp256k1.Signature.fromCompact(hex(numbers)), message, requireLowS = false))
        }
    }
}

internal class P256SignatureTest : EcdsaSignatureTest<P256.PublicKey, P256.Signature>(p256Keys)
