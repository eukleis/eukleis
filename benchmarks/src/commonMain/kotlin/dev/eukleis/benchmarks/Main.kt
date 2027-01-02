package dev.eukleis.benchmarks

import dev.eukleis.ciphers.Aead
import dev.eukleis.ciphers.Aes256Gcm
import dev.eukleis.ciphers.ChaCha20Poly1305
import dev.eukleis.ciphers.XChaCha20Poly1305
import dev.eukleis.curves.curve25519.Curve25519
import dev.eukleis.curves.curve25519.Edwards25519
import dev.eukleis.curves.curve25519.FieldElement as Curve25519FieldElement
import dev.eukleis.curves.edwards.BasePointTable as EdwardsBasePointTable
import dev.eukleis.curves.edwards.VerificationKey
import dev.eukleis.curves.edwards.publicKeyOf
import dev.eukleis.curves.edwards.sign
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.montgomery.publicKeyOf
import dev.eukleis.curves.montgomery.sharedSecret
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
import dev.eukleis.hashes.keccak256
import dev.eukleis.hashes.sha256
import dev.eukleis.hashes.sha3_256
import dev.eukleis.hashes.sha512
import dev.eukleis.hashes.shake128
import dev.eukleis.pq.MlKem1024
import dev.eukleis.pq.MlKem512
import dev.eukleis.pq.MlKem768
import dev.eukleis.pq.MlKemPrivateKey
import dev.eukleis.pq.MlKemPublicKey
import kotlin.time.Duration.Companion.seconds

/**
 * Measures the hash functions, the ciphers, the arithmetic of the curves, the multiplications of
 * points, the signatures of secp256k1 and P-256, X25519, Ed25519, and ML-KEM.
 *
 * With the argument `timing`, it measures whether times depend on a secret instead. A number after
 * it gives the seconds for each function.
 */
@Suppress("UnsafeCallOnNullableType")
public fun main(args: Array<String>) {
    if (args.firstOrNull() == "timing") {
        measureTiming(time = (args.getOrNull(1)?.toInt() ?: 10).seconds)
        return
    }

    measureHash("SHA-256", ::sha256)
    measureHash("SHA-512", ::sha512)
    measureHash("SHA3-256", ::sha3_256)
    measureHash("Keccak-256", ::keccak256)
    measureHash("SHAKE128 to 32 bytes") { shake128(it, 32) }
    val seed = ByteArray(34) { it.toByte() }
    measure("SHAKE128 16384 bytes of output", operations = 1) { shake128(seed, 16384)[0].toInt() }

    measureCipher("ChaCha20-Poly1305", ChaCha20Poly1305.NONCE_SIZE, ::ChaCha20Poly1305)
    measureCipher("XChaCha20-Poly1305", XChaCha20Poly1305.NONCE_SIZE, ::XChaCha20Poly1305)
    measureCipher("AES-256-GCM", Aes256Gcm.NONCE_SIZE, ::Aes256Gcm)

    val x = ByteArray(32) { (7 * it + 1).toByte() }
    val y = ByteArray(32) { (11 * it + 5).toByte() }

    measureModularInteger("secp256k1 p", Secp256k1FieldElement.fromBytes(x)!!, Secp256k1FieldElement.fromBytes(y)!!)
    measureModularInteger("secp256k1 n", Secp256k1Scalar.fromBytes(x)!!, Secp256k1Scalar.fromBytes(y)!!)
    measureModularInteger("p256 p", P256FieldElement.fromBytes(x)!!, P256FieldElement.fromBytes(y)!!)
    measureModularInteger("p256 n", P256Scalar.fromBytes(x)!!, P256Scalar.fromBytes(y)!!)

    measureCurve("secp256k1", Secp256k1Curve, Secp256k1Scalar.fromBytes(x)!!, Secp256k1Scalar.fromBytes(y)!!)
    measureCurve("p256", P256Curve, P256Scalar.fromBytes(x)!!, P256Scalar.fromBytes(y)!!)
    measureSchnorr(privateKey = x, message = y)

    measureModularInteger("curve25519 p", Curve25519FieldElement.fromBytesReduced(x), Curve25519FieldElement.fromBytesReduced(y))
    measureX25519(privateKey = x, peerPrivateKey = y)
    measureEd25519(privateKey = x, message = y)

    measureMlKem("ML-KEM-512", MlKem512.PrivateKey::fromSeed, MlKem512.PublicKey::fromBytes)
    measureMlKem("ML-KEM-768", MlKem768.PrivateKey::fromSeed, MlKem768.PublicKey::fromBytes)
    measureMlKem("ML-KEM-1024", MlKem1024.PrivateKey::fromSeed, MlKem1024.PublicKey::fromBytes)
}

private fun <K : MlKemPublicKey> measureMlKem(
    name: String,
    privateKeyOf: (seed: ByteArray) -> MlKemPrivateKey<K>,
    publicKeyOf: (bytes: ByteArray) -> K,
) {
    val seed = ByteArray(64) { (7 * it + 1).toByte() }
    measure("$name key pair", operations = 1) { privateKeyOf(seed).publicKey.toBytes()[0].toInt() }

    // A key object stores what its first use computes. So each function has two lines.
    val privateKey = privateKeyOf(seed)
    val publicKey = privateKey.publicKey
    val bytes = publicKey.toBytes()
    measure("$name encapsulate", operations = 1) { publicKeyOf(bytes).encapsulate().sharedSecret[0].toInt() }
    measure("$name encapsulate again", operations = 1) { publicKey.encapsulate().sharedSecret[0].toInt() }
    val ciphertext = publicKey.encapsulate().ciphertext
    measure("$name decapsulate", operations = 1) { privateKeyOf(seed).decapsulate(ciphertext)[0].toInt() }
    measure("$name decapsulate again", operations = 1) { privateKey.decapsulate(ciphertext)[0].toInt() }
}

private fun measureHash(name: String, hash: (message: ByteArray) -> ByteArray) {
    for (size in listOf(64, 16384)) {
        val message = ByteArray(size) { (13 * it + 3).toByte() }
        measure("$name $size bytes", operations = 1) { hash(message)[0].toInt() }
    }
}

private fun measureCipher(name: String, nonceSize: Int, cipherOf: (key: ByteArray) -> Aead) {
    val key = ByteArray(32) { (7 * it + 1).toByte() }
    val nonce = ByteArray(nonceSize) { (11 * it + 5).toByte() }
    for (size in listOf(64, 8192, 262144)) {
        val plaintext = ByteArray(size) { (13 * it + 3).toByte() }
        // A new object for each message, because an object encrypts under a nonce only once.
        measure("$name encrypt $size bytes", operations = 1) {
            cipherOf(key).encrypt(plaintext, nonce)[0].toInt()
        }
        val cipher = cipherOf(key)
        val ciphertext = cipher.encrypt(plaintext, nonce)
        measure("$name decrypt $size bytes", operations = 1) {
            cipher.decrypt(ciphertext, nonce)[0].toInt()
        }
    }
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

private fun measureX25519(privateKey: ByteArray, peerPrivateKey: ByteArray) {
    measure("X25519 public key", operations = 1) {
        Curve25519.publicKeyOf(privateKey)[0].toInt()
    }
    val peerPublicKey = Curve25519.publicKeyOf(peerPrivateKey)
    measure("X25519 shared secret", operations = 1) {
        Curve25519.sharedSecret(privateKey, peerPublicKey)[0].toInt()
    }
}

private fun measureEd25519(privateKey: ByteArray, message: ByteArray) {
    measure("Ed25519 table of B", operations = 1) {
        val entry = Edwards25519.newPreparedPoint()
        EdwardsBasePointTable(Edwards25519).select(position = 0, digit = 1, entry)
        entry.sum.limbs[0]
    }
    measure("Ed25519 public key", operations = 1) {
        Edwards25519.publicKeyOf(privateKey)[0].toInt()
    }
    val publicKey = Edwards25519.publicKeyOf(privateKey)
    measure("Ed25519 sign", operations = 1) {
        Edwards25519.sign(privateKey, publicKey, message)[0].toInt()
    }
    val signature = Edwards25519.sign(privateKey, publicKey, message)
    measure("Ed25519 verify", operations = 1) {
        // A new object, because the other signatures decode the public key for each call too.
        if (VerificationKey(Edwards25519, publicKey).isSignature(signature, message, isStrict = false)) 1 else 0
    }
    val key = VerificationKey(Edwards25519, publicKey)
    measure("Ed25519 verify again", operations = 1) {
        if (key.isSignature(signature, message, isStrict = false)) 1 else 0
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
