@file:OptIn(InternalEukleisApi::class, ExperimentalNativeApi::class)

package dev.eukleis.constanttime

import dev.eukleis.ciphers.Aead
import dev.eukleis.ciphers.Aes256Gcm
import dev.eukleis.ciphers.ChaCha20Poly1305
import dev.eukleis.ciphers.XChaCha20Poly1305
import dev.eukleis.ciphers.aes.AesGcm
import dev.eukleis.ciphers.aes.hardwareAesGcm
import dev.eukleis.ciphers.chacha.ChaCha20
import dev.eukleis.ciphers.chacha.ChaChaPoly1305
import dev.eukleis.ciphers.chacha.VectorChaChaPoly1305
import dev.eukleis.ciphers.chacha.processorHasAvx2
import dev.eukleis.core.InternalEukleisApi
import dev.eukleis.core.bytesToHex
import dev.eukleis.core.equalBytes
import dev.eukleis.core.hexToBytes
import dev.eukleis.core.maskOf
import dev.eukleis.curves.Ed25519
import dev.eukleis.curves.P256
import dev.eukleis.curves.Secp256k1
import dev.eukleis.curves.X25519
import dev.eukleis.curves.curve25519.Curve25519
import dev.eukleis.curves.curve25519.Edwards25519
import dev.eukleis.curves.edwards.publicKeyOf
import dev.eukleis.curves.edwards.sign
import dev.eukleis.curves.modular.ModularInteger
import dev.eukleis.curves.montgomery.publicKeyOf
import dev.eukleis.curves.montgomery.sharedSecret
import dev.eukleis.curves.secp256k1.signSchnorr
import dev.eukleis.curves.weierstrass.DeterministicNonces
import dev.eukleis.curves.weierstrass.WeierstrassCurve
import dev.eukleis.curves.weierstrass.publicKeyOf
import dev.eukleis.curves.weierstrass.sharedSecret
import dev.eukleis.curves.weierstrass.signDigest
import dev.eukleis.hashes.hkdfSha256
import dev.eukleis.hashes.hmacSha256
import dev.eukleis.hashes.sha2.BlockwiseSha256
import dev.eukleis.hashes.sha2.HardwareSha256
import dev.eukleis.hashes.sha2.hardwareSha256
import dev.eukleis.hashes.sha3_256
import dev.eukleis.hashes.sha512
import dev.eukleis.hashes.shake128
import dev.eukleis.pq.MlKem768
import dev.eukleis.pq.mlkem.DecapsulationKey
import dev.eukleis.pq.mlkem.EncapsulationKey
import dev.eukleis.pq.mlkem.ParameterSet
import dev.eukleis.pq.mlkem.generateKey
import kotlin.experimental.ExperimentalNativeApi

private val key = ByteArray(32) { (7 * it + 90).toByte() }
private val otherKey = ByteArray(32) { (5 * it + 40).toByte() }

/** Long enough for each way that the ciphers take: several blocks at once, single blocks, and a part of one. */
private val message = ByteArray(300) { (3 * it).toByte() }
private val longMessage = ByteArray(700) { (3 * it).toByte() }

/** ChaCha20-Poly1305 with the vectors of the processor. */
private class VectorChaCha20Poly1305(key: ByteArray, usesAvx2: Boolean) :
    Aead(ChaCha20Poly1305.NONCE_SIZE, VectorChaChaPoly1305(key, ::ChaCha20, usesAvx2))

/** ChaCha20-Poly1305 in Kotlin code. */
private class KotlinChaCha20Poly1305(key: ByteArray) :
    Aead(ChaCha20Poly1305.NONCE_SIZE, ChaChaPoly1305(key, ::ChaCha20))

/** AES-256-GCM with the AES instructions. The program ends on a processor that has none. */
private class HardwareAes256Gcm(key: ByteArray) :
    Aead(Aes256Gcm.NONCE_SIZE..Int.MAX_VALUE, checkNotNull(hardwareAesGcm(key)) { "this processor has no AES instructions" })

/** AES-256-GCM in Kotlin code. */
private class KotlinAes256Gcm(key: ByteArray) : Aead(Aes256Gcm.NONCE_SIZE..Int.MAX_VALUE, AesGcm(key))

/** Each case computes something from a secret and returns a result that depends on the secret. */
internal val cases: Map<String, () -> ByteArray> = buildMap {
    // Valgrind reports both cases when maskOf returns -condition. In a table that is one array of
    // numbers, the compiler made no branch from that mask.
    put("maskOf-table") {
        val table = Array(8) { entry -> IntArray(10) { entry * it } }
        byteArrayOf(readEntry(table, secret(key)[0].toInt() and 7).sum().toByte())
    }
    put("maskOf-copy") { chooseArray(key.copyOf(), otherKey, secret(key)[0].toInt() and 1) }

    put("equalBytes") { byteArrayOf(if (equalBytes(secret(key), otherKey)) 1 else 0) }
    // encodeToByteArray would branch on each character.
    put("bytesToHex") { bytesToHex(secret(key)).let { hex -> ByteArray(hex.length) { hex[it].code.toByte() } } }
    put("hexToBytes") { hexToBytes(bytesToHex(secret(key))) }

    // sha256 uses only one of these on a computer.
    put("sha256-kotlin") { blockwiseSha256(secret(message), hardware = null) }
    // Valgrind does not know the SHA instructions of x64, and says so to a program that asks for them.
    // sha256 and the cases of HMAC run the Kotlin code there.
    if (Platform.cpuArchitecture == CpuArchitecture.ARM64) {
        val hardware = checkNotNull(hardwareSha256) { "this processor has no SHA instructions" }
        put("sha256-instructions") { blockwiseSha256(secret(message), hardware) }
        put("sha256-instructions-oneCall") { hardware.digest(secret(message)) }
    }
    put("hmacSha256") { hmacSha256(secret(key), message) }
    // HMAC hashes a key of more than 64 bytes first.
    put("hmacSha256-longKey") { hmacSha256(secret(message), message) }
    put("hkdfSha256") { hkdfSha256(secret(key), salt = null, info = message, length = 80) }
    put("sha512") { sha512(secret(message)) }
    put("sha3_256") { sha3_256(secret(message)) }
    // Several blocks of output, and a part of one.
    put("shake128") { shake128(secret(message), 700) }

    // ChaCha20Poly1305 uses only one of these on a computer.
    putCipher("chaCha20Poly1305-kotlin", ChaCha20Poly1305.NONCE_SIZE, ::KotlinChaCha20Poly1305)
    for (usesAvx2 in setOf(false, processorHasAvx2)) {
        val name = "chaCha20Poly1305-" + if (usesAvx2) "avx2" else "baseline"
        putCipher(name, ChaCha20Poly1305.NONCE_SIZE, { VectorChaCha20Poly1305(it, usesAvx2) })
        // 8 blocks at once, and then single blocks. The other message has only the first of the two.
        putCipher("$name-long", ChaCha20Poly1305.NONCE_SIZE, { VectorChaCha20Poly1305(it, usesAvx2) }, longMessage)
    }
    putCipher("xChaCha20Poly1305", XChaCha20Poly1305.NONCE_SIZE, ::XChaCha20Poly1305)
    // Aes256Gcm uses only one of the two on a computer. So each has cases of its own.
    putCipher("aes256Gcm-instructions", Aes256Gcm.NONCE_SIZE, ::HardwareAes256Gcm)
    putCipher("aes256Gcm-kotlin", Aes256Gcm.NONCE_SIZE, ::KotlinAes256Gcm)
    // The counter starts at a secret here: the hash of the nonce, which depends on the key.
    putCipher("aes256Gcm-instructions-longNonce", nonceSize = message.size, ::HardwareAes256Gcm)
    putCipher("aes256Gcm-kotlin-longNonce", nonceSize = message.size, ::KotlinAes256Gcm)

    put("secp256k1-privateKey") { Secp256k1.PrivateKey.fromBytes(secretNumber(key)).toBytes() }
    putCurve("secp256k1", dev.eukleis.curves.secp256k1.Curve)
    put("secp256k1-schnorr") {
        val publicKey = dev.eukleis.curves.secp256k1.Curve.publicKeyOf(key)
        signSchnorr(secretNumber(key), publicKey, message, auxRand = secret(otherKey))
    }
    put("p256-privateKey") { P256.PrivateKey.fromBytes(secretNumber(key)).toBytes() }
    putCurve("p256", dev.eukleis.curves.p256.Curve)
    put("x25519-privateKey") { X25519.PrivateKey.fromBytes(secret(key)).toBytes() }
    put("x25519-publicKey") { Curve25519.publicKeyOf(secret(key)) }
    put("x25519-sharedSecret") { Curve25519.sharedSecret(secret(key), Curve25519.publicKeyOf(otherKey)) }
    put("ed25519-privateKey") { Ed25519.PrivateKey.fromBytes(secret(key)).toBytes() }
    put("ed25519-publicKey") { Edwards25519.publicKeyOf(secret(key)) }
    put("ed25519-sign") { Edwards25519.sign(secret(key), Edwards25519.publicKeyOf(key), message) }

    put("mlKem768-privateKey") { MlKem768.PrivateKey.fromSeed(secret(key + otherKey)).toSeed() }
    putMlKem("mlKem512", ParameterSet.ML_KEM_512)
    putMlKem("mlKem768", ParameterSet.ML_KEM_768)
    putMlKem("mlKem1024", ParameterSet.ML_KEM_1024)
}

private fun MutableMap<String, () -> ByteArray>.putCipher(
    name: String,
    nonceSize: Int,
    cipherOf: (key: ByteArray) -> Aead,
    plaintext: ByteArray = message,
) {
    val nonce = ByteArray(nonceSize)
    val associatedData = message.copyOf(20)
    put("$name-encrypt") { cipherOf(secret(key)).encrypt(secret(plaintext), nonce, associatedData) }
    put("$name-decrypt") {
        val ciphertext = cipherOf(key).encrypt(plaintext, nonce, associatedData)
        cipherOf(secret(key)).decrypt(ciphertext, nonce, associatedData)
    }
}

private fun <E : ModularInteger<E>, S : ModularInteger<S>> MutableMap<String, () -> ByteArray>.putCurve(
    name: String,
    curve: WeierstrassCurve<E, S>,
) {
    put("$name-publicKey") { curve.publicKeyOf(secretNumber(key)) }
    put("$name-sharedSecret") { curve.sharedSecret(secretNumber(key), curve.publicKeyOf(otherKey)) }
    // Valgrind does not see that such a nonce is below n. So the case after this one signs with
    // another nonce, and no case runs both parts together.
    put("$name-nonce") {
        val nonces = DeterministicNonces(secret(key), otherKey, extraEntropy = secret(otherKey))
        nonces.next() + nonces.next()
    }
    put("$name-ecdsa") { curve.signDigest(secretNumber(key), otherKey) { secretNumber(otherKey) }.compact }
}

private fun MutableMap<String, () -> ByteArray>.putMlKem(name: String, parameters: ParameterSet) {
    // The seed of the matrix comes from a secret, so Valgrind takes the whole public key for a secret.
    // accepted.supp lists the branches that depend only on the public key. The other cases start from
    // a public key that Valgrind takes for public.
    put("$name-generate") {
        val privateKey = generateKey(parameters, secret(key + otherKey))
        privateKey.encapsulationKey.bytes + bytesOf(privateKey.s)
    }
    put("$name-encapsulate") {
        val publicKey = EncapsulationKey(parameters, generateKey(parameters, key + otherKey).encapsulationKey.bytes)
        val encapsulation = publicKey.encapsulate(secret(key))
        encapsulation.ciphertext + encapsulation.sharedSecret
    }
    // One byte decides whether the ciphertext is right.
    for ((kind, change) in listOf("" to 0, "-wrong" to 1)) {
        put("$name-decapsulate$kind") {
            val privateKey = generateKey(parameters, key + otherKey)
            val publicKey = EncapsulationKey(parameters, privateKey.encapsulationKey.bytes)
            val ciphertext = publicKey.encapsulate(message.copyOf(32)).ciphertext
            ciphertext[0] = (ciphertext[0].toInt() xor change).toByte()
            val s = secret(bytesOf(privateKey.s))
            val secretS = ShortArray(s.size / 2) { ((s[2 * it].toInt() and 0xff) or (s[2 * it + 1].toInt() shl 8)).toShort() }
            DecapsulationKey(publicKey, secretS, z = secret(otherKey)).decapsulate(ciphertext)
        }
    }
}

private fun bytesOf(numbers: ShortArray) = ByteArray(2 * numbers.size) { (numbers[it / 2].toInt() shr (8 * (it % 2))).toByte() }

private fun blockwiseSha256(message: ByteArray, hardware: HardwareSha256?): ByteArray =
    BlockwiseSha256(hardware).run {
        update(message, 0, message.size)
        digest()
    }

/** A copy of entry [number] of [table]. It reads all entries. */
private fun readEntry(table: Array<IntArray>, number: Int): IntArray {
    val entry = IntArray(table[0].size)
    for (candidate in table.indices) {
        // The difference minus 1 is negative only for 0.
        val mask = maskOf(((candidate xor number) - 1) ushr 31)
        for (index in entry.indices) entry[index] = entry[index] or (table[candidate][index] and mask)
    }
    return entry
}

/** [bytes], which gets the content of [other] when [condition] is 1. */
private fun chooseArray(bytes: ByteArray, other: ByteArray, condition: Int): ByteArray {
    val mask = maskOf(condition)
    for (index in bytes.indices) {
        bytes[index] = (bytes[index].toInt() xor (mask and (bytes[index].toInt() xor other[index].toInt()))).toByte()
    }
    return bytes
}
