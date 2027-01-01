package dev.eukleis.curves.montgomery

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger

// What the keys of every such curve do. A private key is any 32 bytes, and a public key is u of a
// point in 32 bytes.

/**
 * The bytes that [publicKey] has when its number is below p and its unused bits are 0.
 *
 * It throws an [IllegalArgumentException] when [publicKey] has another size or a low order. With a
 * key of low order, every private key gives the same shared secret, so anyone knows the secret.
 */
internal fun <E : ModularInteger<E>> MontgomeryCurve<E>.canonicalPublicKey(publicKey: ByteArray): ByteArray {
    require(publicKey.size == BYTES) { "a public key has $BYTES bytes, not ${publicKey.size}" }
    val u = decodeU(publicKey)
    require(lowOrderU.none { it.isEqualTo(u) == 1 }) { "the public key is a point of low order" }
    return encodeU(u)
}

/**
 * The public key of [privateKey]. RFC 7748 defines it as the result of [multiply] for u of the base
 * point, and [MontgomeryCurve.multiplyBase] gives the same number in less time.
 */
internal fun <E : ModularInteger<E>> MontgomeryCurve<E>.publicKeyOf(privateKey: ByteArray): ByteArray {
    val scalar = privateKey.copyOf()
    clamp(scalar)
    scalar.reverse()
    val u = multiplyBase(scalar)
    scalar.fill(0)
    return encodeU(u)
}

/**
 * The shared secret of [privateKey] and the owner of [publicKey], which [canonicalPublicKey] accepts.
 * It is never 0: a scalar after [MontgomeryCurve.clamp] is a multiple of the cofactor, and the
 * other factor is smaller than the large prime in the order of the curve and the one of its twist.
 */
internal fun <E : ModularInteger<E>> MontgomeryCurve<E>.sharedSecret(privateKey: ByteArray, publicKey: ByteArray): ByteArray =
    multiply(privateKey, decodeU(publicKey))
