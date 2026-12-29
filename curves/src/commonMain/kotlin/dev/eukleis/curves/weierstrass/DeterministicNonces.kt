package dev.eukleis.curves.weierstrass

import dev.eukleis.hashes.HmacSha256
import dev.eukleis.hashes.hmacSha256

/**
 * The nonces of RFC 6979, section 3.2, with SHA-256 and for a curve whose order n has 256 bits.
 * One HMAC gives one nonce then, and no bits have to be cut off.
 *
 * The nonces are as secret as the private key. The caller overwrites the ones it gets, and calls
 * [clear] in the end.
 *
 * @param privateKey 32 bytes
 * @param digest the digest mod n, in 32 bytes
 * @param extraEntropy the additional data of section 3.6, or null for none
 */
internal class DeterministicNonces(privateKey: ByteArray, digest: ByteArray, extraEntropy: ByteArray?) {
    // K and V of the RFC. A new array takes the place of the old one, which is overwritten.
    private var key = ByteArray(32)
        set(new) {
            field.fill(0)
            field = new
        }
    private var value = ByteArray(32) { 1 }
        set(new) {
            field.fill(0)
            field = new
        }
    private var isNew = true

    init {
        val seed = listOfNotNull(privateKey, digest, extraEntropy)
        mix(0, seed)
        mix(1, seed)
    }

    private fun mix(separator: Byte, seed: List<ByteArray>) {
        val mac = HmacSha256(key).update(value).update(byteArrayOf(separator))
        for (part in seed) mac.update(part)
        key = mac.digest()
        value = hmacSha256(key, value)
    }

    /** The next nonce, in 32 bytes with the highest first. It can be 0, or n or more. */
    fun next(): ByteArray {
        if (!isNew) mix(0, emptyList())
        isNew = false
        value = hmacSha256(key, value)
        return value.copyOf()
    }

    fun clear() {
        key.fill(0)
        value.fill(0)
    }
}
