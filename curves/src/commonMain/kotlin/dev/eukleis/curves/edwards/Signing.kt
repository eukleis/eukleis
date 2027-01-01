package dev.eukleis.curves.edwards

import dev.eukleis.curves.modular.BYTES
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.hashes.Sha512
import dev.eukleis.hashes.sha512

// What EdDSA does with a private key, as RFC 8032, sections 5.1.5 and 5.1.6, defines it for
// SHA-512. The names A, B, R, S, k and r are those of the RFC. A private key is any 32 bytes. Its
// digest holds the secret scalar in the first half and the prefix for the nonces in the second.
//
// The RFC writes numbers with the lowest byte first, and a scalar here has the highest first.

/** The public key of [privateKey]: the 32 bytes of the point A. */
internal fun <E : ModularInteger<E>> EdwardsCurve<E>.publicKeyOf(privateKey: ByteArray): ByteArray {
    val digest = sha512(privateKey)
    val scalar = scalarOf(digest)
    digest.fill(0)
    val point = multiplyBase(scalar)
    scalar.fill(0)
    return encodePoint(point)
}

/**
 * The signature of [message], which has 64 bytes: R and S.
 *
 * @param publicKey the public key of [privateKey]. Another one gives the private key away: two
 * signatures of one message with different public keys have the same nonce.
 */
internal fun <E : ModularInteger<E>> EdwardsCurve<E>.sign(privateKey: ByteArray, publicKey: ByteArray, message: ByteArray): ByteArray {
    // The only read of the caller's array, which another thread can change during the call. The
    // nonce r and the challenge k both come from the message. If they came from two reads, one nonce
    // could sign two messages, and two such signatures give the private key away.
    val ownMessage = message.copyOf()
    val digest = sha512(privateKey)
    val scalar = scalarOf(digest)
    val nonceDigest = Sha512().update(digest, BYTES).update(ownMessage).digest()
    digest.fill(0)
    val nonce = scalarOfDigest(nonceDigest)

    val r = encodePoint(multiplyBase(nonce))
    val challenge = scalarOfDigest(Sha512().update(r).update(publicKey).update(ownMessage).digest())
    // S = r + k·scalar
    val s = scalars.multiplyAndAdd(challenge, scalar, nonce)
    scalar.fill(0)
    nonce.fill(0)
    s.reverse()
    return r + s
}

/** The secret scalar that belongs to the [digest] of a private key. It changes bits of the digest. */
private fun EdwardsCurve<*>.scalarOf(digest: ByteArray): ByteArray {
    clamp(digest)
    val scalar = digest.copyOf(BYTES)
    scalar.reverse()
    return scalar
}

/** The number in the 64 bytes of [digest] mod n. It overwrites the digest. */
internal fun EdwardsCurve<*>.scalarOfDigest(digest: ByteArray): ByteArray {
    digest.reverse()
    val scalar = scalars.remainder(digest)
    digest.fill(0)
    return scalar
}
