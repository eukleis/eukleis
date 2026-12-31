package dev.eukleis.curves.weierstrass

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger

// What the private keys of every curve do. A private key is a number from 1 to n-1, in 32 bytes
// with the highest first.

/**
 * A copy of [bytes], which the caller cannot change or overwrite. Throws an
 * [IllegalArgumentException] unless they have the size of a private key.
 */
internal fun copyOfPrivateKey(bytes: ByteArray): ByteArray {
    // Before the copy, because an array of another size can hold a key too, with a 0 before it.
    require(bytes.size == BYTES) { "a private key has $BYTES bytes, not ${bytes.size}" }
    return bytes.copyOf()
}

/**
 * Throws an [IllegalArgumentException] when the 32 [bytes] are not a private key. Its message holds
 * none of the bytes.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.requirePrivateKey(bytes: ByteArray) {
    require(isPrivateKey(bytes)) { "the private key is not a number from 1 to n-1" }
}

/**
 * The random source gets this many tries to give a private key. One try fails with a chance of
 * less than 2^-32 on both curves, so all of them fail only when the source is broken.
 */
private const val DRAWS = 8

/**
 * A new private key: the first 32 bytes from [randomBytes] that are a number from 1 to n-1. So
 * every such number is equally likely, which a remainder mod n would not give.
 *
 * It throws an [IllegalStateException] when [DRAWS] calls of [randomBytes] give no such number.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.newPrivateKey(randomBytes: () -> ByteArray): ByteArray {
    repeat(DRAWS) {
        val bytes = randomBytes()
        if (isPrivateKey(bytes)) return bytes
    }
    error("the random source gave no number from 1 to n-1 in $DRAWS draws")
}

/** The public key of [privateKey], in uncompressed form. */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.publicKeyOf(privateKey: ByteArray): ByteArray {
    val scalar = checkNotNull(scalarFromBytes(privateKey))
    val point = multiplyBase(scalar)
    scalar.clear()
    point.normalize()
    return encodePoint(point)
}

/**
 * x of the point [privateKey]·[publicKey], in 32 bytes. [publicKey] is in one of its two forms.
 *
 * It throws an [IllegalArgumentException] when [publicKey] is not a point of this curve. The
 * product with a point of another curve could tell parts of the private key.
 */
internal fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.sharedSecret(
    privateKey: ByteArray,
    publicKey: ByteArray,
): ByteArray {
    val point = decodePoint(publicKey)
    val scalar = checkNotNull(scalarFromBytes(privateKey))
    // Never the identity: the scalar is from 1 to n-1, and n is the order of every point, because
    // n is a prime.
    val product = multiply(scalar, point)
    scalar.clear()
    product.normalize()
    val x = product.x.toBytes()
    product.clear()
    return x
}

/** Whether the number in the 32 [bytes] is from 1 to n-1. */
private fun <E : ModularInteger<E>, S : ModularInteger<S>> WeierstrassCurve<E, S>.isPrivateKey(bytes: ByteArray): Boolean {
    val scalar = scalarFromBytes(bytes) ?: return false
    val isZero = scalar.isZero()
    scalar.clear()
    return isZero == 0
}
