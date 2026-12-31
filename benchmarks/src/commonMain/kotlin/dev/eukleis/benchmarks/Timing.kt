package dev.eukleis.benchmarks

import dev.eukleis.ciphers.Aes256Gcm
import dev.eukleis.ciphers.InvalidCiphertextException
import dev.eukleis.curves.P256
import dev.eukleis.curves.Secp256k1
import kotlin.random.Random
import kotlin.time.Duration

/**
 * The private key 1. All but one of its digits are 0, and so is most of what a multiplication
 * computes with it. No key differs more from a random one.
 */
private val ONE = bytesOf(1)

/**
 * With the private key [ONE], the nonce of RFC 6979 for this digest starts with 24 zero bits, on
 * both curves. When signing takes less time for a short nonce, an attacker who measures many
 * signatures can compute the private key.
 */
private val DIGEST = bytesOf(26_006_608)

/** The same for the nonce of BIP-340, with the auxiliary data [AUX_RAND]. */
private val MESSAGE = bytesOf(38_985_061)

private val AUX_RAND = ByteArray(32)

private val NONCE = ByteArray(Aes256Gcm.NONCE_SIZE)

/**
 * Measures whether the time of a function depends on its secret, with [time] for each function.
 *
 * It compares one secret that is always the same with a new random one for each call. For the
 * comparison of a tag, both inputs have a wrong tag: one differs from the right tag in its first
 * byte, and the other in its last byte.
 */
internal fun measureTiming(time: Duration) {
    val rightTag = Aes256Gcm(ONE).encrypt(ByteArray(0), NONCE)
    val wrongInFirstByte = { rightTag.copyOf().also { it[0] = (it[0] + 1).toByte() } }
    val wrongInLastByte = { rightTag.copyOf().also { it[it.lastIndex] = (it[it.lastIndex] + 1).toByte() } }

    val noticesControl = compareTimes("control: stops at the first wrong byte", time, wrongInFirstByte, wrongInLastByte) { tag ->
        refusalOf { decryptWithEarlyStop(tag) }
    }
    check(noticesControl) { "the test does not notice the control, so it would not notice such an error in Eukleis: run it again" }
    compareTimes("AES-256-GCM decrypt, wrong tag", time, wrongInFirstByte, wrongInLastByte) { tag ->
        refusalOf { Aes256Gcm(ONE).decrypt(tag, NONCE) }
    }

    // The first 32 bytes are the key, and the others are the plaintext.
    compareTimes("AES-256-GCM encrypt", time, { ByteArray(96) }, { Random.nextBytes(96) }) { secret ->
        Aes256Gcm(secret.copyOf(32)).encrypt(secret.copyOfRange(32, 96), NONCE)
    }

    val newSecp256k1Key = { Secp256k1.PrivateKey.generate().toBytes() }
    val secp256k1Peer = Secp256k1.PrivateKey.fromBytes(DIGEST).publicKey
    compareTimes("secp256k1 ECDSA sign", time, { ONE }, newSecp256k1Key) { key ->
        Secp256k1.PrivateKey.fromBytes(key).signDigest(DIGEST)
    }
    compareTimes("secp256k1 Schnorr sign", time, { ONE }, ::newKeyWithEvenY) { key ->
        Secp256k1.PrivateKey.fromBytes(key).signSchnorr(MESSAGE, AUX_RAND)
    }
    compareTimes("secp256k1 ECDH", time, { ONE }, newSecp256k1Key) { key ->
        Secp256k1.PrivateKey.fromBytes(key).sharedSecret(secp256k1Peer)
    }

    val newP256Key = { P256.PrivateKey.generate().toBytes() }
    val p256Peer = P256.PrivateKey.fromBytes(DIGEST).publicKey
    compareTimes("p256 ECDSA sign", time, { ONE }, newP256Key) { key ->
        P256.PrivateKey.fromBytes(key).signDigest(DIGEST)
    }
    compareTimes("p256 ECDH", time, { ONE }, newP256Key) { key ->
        P256.PrivateKey.fromBytes(key).sharedSecret(p256Peer)
    }
}

/**
 * A new private key whose public key has an even y, as that of [ONE] has. Signing takes one more
 * step for an odd y. That tells no secret, because y is public.
 */
private fun newKeyWithEvenY(): ByteArray {
    while (true) {
        val key = Secp256k1.PrivateKey.generate()
        if (key.publicKey.toBytes(compressed = true)[0].toInt() == 2) return key.toBytes()
    }
}

/** Does what `decrypt` does for an empty message, but the comparison of the tag stops at the first wrong byte. */
private fun decryptWithEarlyStop(tag: ByteArray) {
    val rightTag = Aes256Gcm(ONE).encrypt(ByteArray(0), NONCE)
    for (index in rightTag.indices) {
        if (rightTag[index] != tag[index]) throw InvalidCiphertextException("wrong tag")
    }
}

/** The exception that [decrypt] throws. It has to refuse its input. */
private inline fun refusalOf(decrypt: () -> Unit): InvalidCiphertextException {
    try {
        decrypt()
    } catch (refusal: InvalidCiphertextException) {
        return refusal
    }
    error("a wrong tag was accepted")
}

/** [number] in 32 bytes, with the highest byte first. */
private fun bytesOf(number: Int): ByteArray = ByteArray(32) { index -> if (index < 28) 0 else (number shr (8 * (31 - index))).toByte() }
