package dev.eukleis.benchmarks

import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.p256.Curve as P256Curve
import dev.eukleis.curves.p256.FieldElement as P256FieldElement
import dev.eukleis.curves.p256.Scalar as P256Scalar
import dev.eukleis.curves.secp256k1.Curve as Secp256k1Curve
import dev.eukleis.curves.secp256k1.FieldElement as Secp256k1FieldElement
import dev.eukleis.curves.secp256k1.Scalar as Secp256k1Scalar
import dev.eukleis.curves.secp256k1.decodeXOnlyPublicKey
import dev.eukleis.curves.secp256k1.signSchnorr
import dev.eukleis.curves.secp256k1.verifySchnorr
import dev.eukleis.curves.weierstrass.BasePointTable
import dev.eukleis.curves.weierstrass.WeierstrassCurve
import dev.eukleis.curves.weierstrass.multiply
import dev.eukleis.curves.weierstrass.multiplyAndAddVariableTime
import dev.eukleis.curves.weierstrass.multiplyBase
import dev.eukleis.curves.weierstrass.publicKeyOf
import dev.eukleis.curves.weierstrass.signDigest
import dev.eukleis.curves.weierstrass.verifyDigest
import dev.eukleis.curves.weierstrass.xOf

/** Measures the arithmetic of the curves, the multiplications of points, and the signatures. */
public fun main() {
    val x = ByteArray(32) { (7 * it + 1).toByte() }
    val y = ByteArray(32) { (11 * it + 5).toByte() }

    measureModularInteger("secp256k1 p", Secp256k1FieldElement.fromBytes(x)!!, Secp256k1FieldElement.fromBytes(y)!!)
    measureModularInteger("secp256k1 n", Secp256k1Scalar.fromBytes(x)!!, Secp256k1Scalar.fromBytes(y)!!)
    measureModularInteger("p256 p", P256FieldElement.fromBytes(x)!!, P256FieldElement.fromBytes(y)!!)
    measureModularInteger("p256 n", P256Scalar.fromBytes(x)!!, P256Scalar.fromBytes(y)!!)

    measureCurve("secp256k1", Secp256k1Curve, Secp256k1Scalar.fromBytes(x)!!, Secp256k1Scalar.fromBytes(y)!!)
    measureCurve("p256", P256Curve, P256Scalar.fromBytes(x)!!, P256Scalar.fromBytes(y)!!)
    measureSchnorr(privateKey = x, message = y)
}

private fun measureSchnorr(privateKey: ByteArray, message: ByteArray) {
    val publicKey = Secp256k1Curve.publicKeyOf(privateKey)
    val auxRand = ByteArray(32)
    measure("secp256k1 Schnorr sign", operations = 1) {
        signSchnorr(privateKey, publicKey, message, auxRand)[0].toInt()
    }
    val xOnlyPublicKey = decodeXOnlyPublicKey(xOf(publicKey))
    val signature = signSchnorr(privateKey, publicKey, message, auxRand)
    measure("secp256k1 Schnorr verify", operations = 1) {
        if (verifySchnorr(xOnlyPublicKey, signature, message)) 1 else 0
    }
}

private fun <E : ModularInteger<E>, S : ModularInteger<S>> measureCurve(name: String, curve: WeierstrassCurve<E, S>, a: S, b: S) {
    val x = curve.newFieldElement()
    val y = curve.newFieldElement()
    measure("$name table of G", operations = 1) {
        BasePointTable(curve).select(position = 0, digit = 1, x, y)
        x.limbs[0]
    }
    measure("$name a*G", operations = 1) {
        curve.multiplyBase(a).x.limbs[0]
    }
    val point = curve.multiplyBase(b)
    measure("$name b*P", operations = 1) {
        curve.multiply(b, point).x.limbs[0]
    }
    measure("$name a*G + b*P", operations = 1) {
        curve.multiplyAndAddVariableTime(a, b, point).x.limbs[0]
    }

    val privateKey = a.toBytes()
    val publicKey = curve.publicKeyOf(privateKey)
    val digest = b.toBytes()
    val signature = curve.signDigest(privateKey, digest, extraEntropy = null).compact
    measure("$name sign", operations = 1) {
        curve.signDigest(privateKey, digest, extraEntropy = null).recoveryId
    }
    measure("$name verify", operations = 1) {
        if (curve.verifyDigest(publicKey, digest, signature, requireLowS = false)) 1 else 0
    }
}

private fun <E : ModularInteger<E>> measureModularInteger(modulus: String, x: E, y: E) {
    // Each operation needs the result of the one before it, as in the formulas for points.
    measure("$modulus product", OPERATIONS) {
        repeat(OPERATIONS) { x.setToProduct(x, y) }
        x.limbs[0]
    }
    measure("$modulus square", OPERATIONS) {
        repeat(OPERATIONS) { x.setToSquare(x) }
        x.limbs[0]
    }
    measure("$modulus sum", OPERATIONS) {
        repeat(OPERATIONS) { x.setToSum(x, y) }
        x.limbs[0]
    }
    measure("$modulus difference", OPERATIONS) {
        repeat(OPERATIONS) { x.setToDifference(x, y) }
        x.limbs[0]
    }
    measure("$modulus inverse", operations = 1) {
        x.setToInverse(x)
        x.limbs[0]
    }
}

private const val OPERATIONS = 100
