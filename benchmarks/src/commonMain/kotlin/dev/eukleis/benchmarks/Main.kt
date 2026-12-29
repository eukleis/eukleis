package dev.eukleis.benchmarks

import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.p256.FieldElement as P256FieldElement
import dev.eukleis.curves.p256.Scalar as P256Scalar
import dev.eukleis.curves.secp256k1.FieldElement as Secp256k1FieldElement
import dev.eukleis.curves.secp256k1.Scalar as Secp256k1Scalar

/** Measures the arithmetic below the curves. */
public fun main() {
    val x = ByteArray(32) { (7 * it + 1).toByte() }
    val y = ByteArray(32) { (11 * it + 5).toByte() }

    measureModularInteger("secp256k1 p", Secp256k1FieldElement.fromBytes(x)!!, Secp256k1FieldElement.fromBytes(y)!!)
    measureModularInteger("secp256k1 n", Secp256k1Scalar.fromBytes(x)!!, Secp256k1Scalar.fromBytes(y)!!)
    measureModularInteger("p256 p", P256FieldElement.fromBytes(x)!!, P256FieldElement.fromBytes(y)!!)
    measureModularInteger("p256 n", P256Scalar.fromBytes(x)!!, P256Scalar.fromBytes(y)!!)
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
