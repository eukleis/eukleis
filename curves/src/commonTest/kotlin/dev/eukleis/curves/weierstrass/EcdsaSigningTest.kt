package dev.eukleis.curves.weierstrass

import dev.eukleis.core.bytesToHex
import dev.eukleis.curves.ecdsaNonces
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.p256Keys
import dev.eukleis.curves.secp256k1Keys
import dev.eukleis.testkit.hex
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [curve] with another base point: [baseX] and [baseY]. All its points except the identity have the
 * order n, so ECDSA works with each of them as the base point.
 *
 * For G, nobody knows a nonce whose point has an x of n or more. Here the nonce 1 gives the base
 * point itself, whose x the test chooses.
 */
private class CurveWithBasePoint<E : ModularInteger<E>, S : ModularInteger<S>>(
    private val curve: WeierstrassCurve<E, S>,
    a: String,
    b: String,
    baseX: String,
    baseY: String,
) : WeierstrassCurve<E, S>(curve.name, curve.requiresLowS) {
    override val a = element(a)
    override val b = element(b)
    override val baseX = element(baseX)
    override val baseY = element(baseY)
    override val order get() = curve.order

    override fun newFieldElement() = curve.newFieldElement()

    override fun fieldElementFromBytes(bytes: ByteArray, offset: Int) = curve.fieldElementFromBytes(bytes, offset)

    override fun setToSquareRoot(result: E, number: E) = curve.setToSquareRoot(result, number)

    override fun newScalar() = curve.newScalar()

    override fun scalarFromBytes(bytes: ByteArray, offset: Int) = curve.scalarFromBytes(bytes, offset)

    override fun scalarFromBytesReduced(bytes: ByteArray) = curve.scalarFromBytesReduced(bytes)

    override fun newArithmetic() = curve.newArithmetic()

    private fun element(hex: String): E = checkNotNull(curve.fieldElementFromBytes(hex(hex.padStart(64, '0')), 0))
}

private fun secp256k1WithBasePoint(x: String, y: String) =
    CurveWithBasePoint(dev.eukleis.curves.secp256k1.Curve, a = "0", b = "7", x, y)

private fun p256WithBasePoint(x: String, y: String) = CurveWithBasePoint(
    dev.eukleis.curves.p256.Curve,
    a = "ffffffff00000001000000000000000000000000fffffffffffffffffffffffc",
    b = "5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b",
    x,
    y,
)

// The nonces of these tests are scripted, because no message is known that makes RFC 6979 give a
// nonce of 0, or one that makes s = 0. WeierstrassPrivateKeyTest has the tests of the
// deterministic nonces, through the public API.
class EcdsaSigningTest {
    private val curves = mapOf(
        "secp256k1" to dev.eukleis.curves.secp256k1.Curve,
        "p256" to dev.eukleis.curves.p256.Curve,
    )

    @Test
    fun theFirstNonceThatGivesASignatureIsUsed() {
        val spare = "2".repeat(64)
        ecdsaNonces.forEachCase { case ->
            val nonces = (case["nonces"].chunked(64) + spare).map(::hex)
            val left = ArrayDeque(nonces)
            val signature = curves.getValue(case["curve"]).signDigest(case.bytes("d"), case.bytes("digest")) { left.removeFirst() }

            assertEquals(case["r"] + case["s"], bytesToHex(signature.compact))
            assertEquals(case.int("recoveryId"), signature.recoveryId)
            // From one nonce and its signature, anyone can compute the private key.
            assertEquals(List(nonces.size - 1) { "0".repeat(64) } + spare, nonces.map(::bytesToHex), "the arrays of the nonces")
        }
    }

    // The private key is 3. x of the base point is n + 2, so r = 2, and the nonce 1 gives
    // s = digest + 2·3. The nonce n-1 gives the point with the other y, which is odd, and -s.
    @Test
    fun theRecoveryIdSaysThatXIsNOrMoreOnSecp256k1() {
        val curve = secp256k1WithBasePoint(
            x = "fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364143",
            y = "c94e559d14883e68cfda34341568bf1127153254788dd974c6af9bb9cd962a5c",
        )
        val minusOne = secp256k1Keys.aroundOrder[0]
        val minus17 = "fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364130"
        // s is 11 or -11, and a low s is 11 for both. The recovery id changes with it.
        curve.assertSignature(nonce = "1", digest = "5", r = "2", s = "b", recoveryId = 2)
        curve.assertSignature(nonce = minusOne, digest = "5", r = "2", s = "b", recoveryId = 2)
        curve.assertSignature(nonce = "1", digest = minus17, r = "2", s = "b", recoveryId = 3)
        curve.assertSignature(nonce = minusOne, digest = minus17, r = "2", s = "b", recoveryId = 3)
    }

    // As above, with n + 3 as x of the base point. s stays as it is: 5 + 3·3 = 14, or -14.
    @Test
    fun theRecoveryIdSaysThatXIsNOrMoreOnP256() {
        val curve = p256WithBasePoint(
            x = "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632554",
            y = "b7b0f3ef25bcb11057f7ba76eb0cd78ea285aba2e67538111ce200179e4a2dc0",
        )
        val minus14 = "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632543"
        curve.assertSignature(nonce = "1", digest = "5", r = "3", s = "e", recoveryId = 2)
        curve.assertSignature(nonce = p256Keys.aroundOrder[0], digest = "5", r = "3", s = minus14, recoveryId = 3)
    }

    // x of the base point is n, so the nonce 1 gives r = 0. P-256 has no point with that x.
    @Test
    fun aNonceThatMakesRZeroIsRefused() {
        val curve = secp256k1WithBasePoint(
            x = secp256k1Keys.aroundOrder[1],
            y = "98f66641cb0ae1776b463ebdee3d77fe2658f021db48e2c8ac7ab4c92f83621e",
        )
        val nonces = listOf(number("1"), number("2"))
        val left = ArrayDeque(nonces)
        val signature = curve.signDigest(number("3"), number("5")) { left.removeFirst() }

        assertEquals(0, left.size, "nonces that are left")
        assertEquals(listOf("0".repeat(64), "0".repeat(64)), nonces.map(::bytesToHex), "the arrays of the nonces")
        val expected = curve.signDigest(number("3"), number("5")) { number("2") }
        assertEquals(bytesToHex(expected.compact), bytesToHex(signature.compact))
    }

    private fun number(hex: String): ByteArray = hex(hex.padStart(64, '0'))

    /** Signs with the private key 3, and also verifies the signature and recovers the public key. */
    private fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.assertSignature(
        nonce: String,
        digest: String,
        r: String,
        s: String,
        recoveryId: Int,
    ) {
        val privateKey = number("3")
        val signature = signDigest(privateKey, number(digest)) { number(nonce) }
        assertEquals(bytesToHex(number(r) + number(s)), bytesToHex(signature.compact), "nonce $nonce, digest $digest")
        assertEquals(recoveryId, signature.recoveryId, "nonce $nonce, digest $digest")

        val publicKey = publicKeyOf(privateKey)
        assertEquals(true, verifyDigest(publicKey, number(digest), signature.compact, requiresLowS))
        assertEquals(bytesToHex(publicKey), bytesToHex(recoverPublicKey(signature.compact, recoveryId, number(digest))))
    }
}
