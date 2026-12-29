package dev.eukleis.curves

import dev.eukleis.testkit.VectorCase
import dev.eukleis.testkit.VectorFile
import dev.eukleis.testkit.hex

/**
 * What the shared tests of the keys need of a curve: its functions in the public API, and numbers
 * of the curve that were computed with Python's integers.
 */
internal class CurveKeys<K : WeierstrassPublicKey<K, S>, S : EcdsaSignature<K, S>>(
    /** The name in the texts of the library. */
    val name: String,
    /** The name in the CSV files. */
    private val nameInVectors: String,
    val generatePrivateKey: () -> WeierstrassPrivateKey<K, S>,
    val privateKeyFromBytes: (ByteArray) -> WeierstrassPrivateKey<K, S>,
    val publicKeyFromBytes: (ByteArray) -> K,
    val signatureFromCompact: (ByteArray, Int?) -> S,
    val signatureFromDer: (ByteArray, Int?) -> S,
    /** n - 1, n and n + 1, where n is the order of the curve. */
    val aroundOrder: List<String>,
    /** (n - 1)/2 and (n + 1)/2 */
    val aroundHalfOfOrder: List<String>,
    /** x and y of a point whose x is so small that x + p has 32 bytes too. y is even. */
    val pointWithSmallX: Pair<String, String>,
    val smallXPlusP: String,
    /** x and y of a point whose y is so small that y + p has 32 bytes too. */
    val pointWithSmallY: Pair<String, String>,
    val smallYPlusP: String,
    val xOfNoPoint: String,
    /** x and y of the base point G. */
    private val basePoint: String,
    /** A public key of another curve. */
    val otherCurvesPublicKey: () -> WeierstrassPublicKey<*, *>,
    /** Reads a signature of another curve in compact form. */
    val otherCurvesSignature: (ByteArray, Int?) -> EcdsaSignature<*, *>,
    /** Whether `sign` makes s low, and `verify` refuses a high s when the caller does not decide. */
    val requiresLowS: Boolean,
    /** The ECDSA vectors of Wycheproof with signatures in DER, and the ones in compact form. */
    val ecdsaDerVectors: VectorFile,
    val ecdsaP1363Vectors: VectorFile,
    /** The ECDH vectors of Wycheproof. */
    private val ecdhVectors: VectorFile,
    /** What stands in front of a public key in [ecdhVectors]. */
    private val ecdhPublicKeyHeaders: List<String>,
) {
    /** Calls [test] with the cases of this curve in one of the CSV files. */
    fun forEachCaseOf(vectors: VectorFile, test: (VectorCase) -> Unit) =
        vectors.forEachCase({ it["curve"] == nameInVectors }, test)

    private fun forEachMultiple(where: (VectorCase) -> Boolean, test: (VectorCase, x: String, y: String) -> Unit) {
        pointMultiples.forEachCase({ it["curve"] == nameInVectors && it["product"] != "identity" && where(it) }) { case ->
            test(case, case["product"].take(64), case["product"].drop(64))
        }
    }

    /** Calls [test] with x and y of each point in the CSV file. */
    fun forEachPoint(test: (x: String, y: String) -> Unit) = forEachMultiple({ true }) { _, x, y -> test(x, y) }

    /** Calls [test] with each private key in the CSV file and x and y of its public key. */
    fun forEachKeyPair(test: (privateKey: ByteArray, x: String, y: String) -> Unit) =
        forEachMultiple({ it["p"] == basePoint }) { case, x, y -> test(case.bytes("k"), x, y) }

    /**
     * Calls [test] with the private key, the public key and the shared secret of the ECDH cases
     * whose public key is valid or not, as [isValid] says.
     *
     * It leaves out the public keys in other ASN.1 structures than the usual one, because the
     * library reads no ASN.1.
     *
     * Wycheproof also has the result "acceptable". It gives it to a compressed key, because some
     * implementations do not support that form. That key counts as valid here. The other two
     * acceptable cases test an ASN.1 parser and count as invalid: without the header, one key is
     * no point of the curve, and the other one has two bytes too many.
     */
    fun forEachEcdhCase(isValid: Boolean, test: (privateKey: ByteArray, publicKey: ByteArray, shared: String) -> Unit) {
        fun headerOf(case: VectorCase) = ecdhPublicKeyHeaders.firstOrNull { case["public"].startsWith(it) }
        ecdhVectors.forEachCase({ case ->
            headerOf(case) != null && isValid == (case["result"] == "valid" || "CompressedPublic" in case.list("flags"))
        }) { case ->
            // A private key has 1 to 33 bytes in the file, some of them zeros in front.
            val privateKey = (ByteArray(32) + case.bytes("private")).takeLast(32).toByteArray()
            test(privateKey, hex(case["public"].removePrefix(checkNotNull(headerOf(case)))), case["shared"])
        }
    }
}

internal val secp256k1Keys = CurveKeys(
    name = "secp256k1",
    nameInVectors = "secp256k1",
    generatePrivateKey = Secp256k1.PrivateKey::generate,
    privateKeyFromBytes = Secp256k1.PrivateKey::fromBytes,
    publicKeyFromBytes = Secp256k1.PublicKey::fromBytes,
    signatureFromCompact = Secp256k1.Signature::fromCompact,
    signatureFromDer = Secp256k1.Signature::fromDer,
    aroundOrder = listOf(
        "fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364140",
        "fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364141",
        "fffffffffffffffffffffffffffffffebaaedce6af48a03bbfd25e8cd0364142",
    ),
    aroundHalfOfOrder = listOf(
        "7fffffffffffffffffffffffffffffff5d576e7357a4501ddfe92f46681b20a0",
        "7fffffffffffffffffffffffffffffff5d576e7357a4501ddfe92f46681b20a1",
    ),
    pointWithSmallX = "1".padStart(64, '0') to "4218f20ae6c646b363db68605822fb14264ca8d2587fdd6fbc750d587e76a7ee",
    smallXPlusP = "fffffffffffffffffffffffffffffffffffffffffffffffffffffffefffffc30",
    pointWithSmallY = "146d3b65add9f54ccca28533c88e2cbc63f7443e1658783ab41f8ef97c2a10b5" to "1".padStart(64, '0'),
    smallYPlusP = "fffffffffffffffffffffffffffffffffffffffffffffffffffffffefffffc30",
    xOfNoPoint = "5".padStart(64, '0'),
    basePoint = "79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798" +
        "483ada7726a3c4655da4fbfc0e1108a8fd17b448a68554199c47d08ffb10d4b8",
    otherCurvesPublicKey = { P256.PrivateKey.fromBytes(privateKeyBytes).publicKey },
    otherCurvesSignature = P256.Signature::fromCompact,
    requiresLowS = true,
    ecdsaDerVectors = secp256k1EcdsaDerWycheproof,
    ecdsaP1363Vectors = secp256k1EcdsaP1363Wycheproof,
    ecdhVectors = secp256k1EcdhWycheproof,
    // The structure that OpenSSL writes, for an uncompressed key and for a compressed one.
    ecdhPublicKeyHeaders = listOf(
        "3056301006072a8648ce3d020106052b8104000a034200",
        "3036301006072a8648ce3d020106052b8104000a032200",
    ),
)

internal val p256Keys = CurveKeys(
    name = "P-256",
    nameInVectors = "p256",
    generatePrivateKey = P256.PrivateKey::generate,
    privateKeyFromBytes = P256.PrivateKey::fromBytes,
    publicKeyFromBytes = P256.PublicKey::fromBytes,
    signatureFromCompact = P256.Signature::fromCompact,
    signatureFromDer = P256.Signature::fromDer,
    aroundOrder = listOf(
        "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632550",
        "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551",
        "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632552",
    ),
    aroundHalfOfOrder = listOf(
        "7fffffff800000007fffffffffffffffde737d56d38bcf4279dce5617e3192a8",
        "7fffffff800000007fffffffffffffffde737d56d38bcf4279dce5617e3192a9",
    ),
    pointWithSmallX = "5".padStart(64, '0') to "459243b9aa581806fe913bce99817ade11ca503c64d9a3c533415c083248fbcc",
    smallXPlusP = "ffffffff00000001000000000000000000000001000000000000000000000004",
    pointWithSmallY = "09e78d4ef60d05f750f6636209092bc43cbdd6b47e11a9de20a9feb2a50bb96c" to "1".padStart(64, '0'),
    smallYPlusP = "ffffffff00000001000000000000000000000001000000000000000000000000",
    xOfNoPoint = "1".padStart(64, '0'),
    basePoint = "6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296" +
        "4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5",
    otherCurvesPublicKey = { Secp256k1.PrivateKey.fromBytes(privateKeyBytes).publicKey },
    otherCurvesSignature = Secp256k1.Signature::fromCompact,
    requiresLowS = false,
    ecdsaDerVectors = p256EcdsaDerWycheproof,
    ecdsaP1363Vectors = p256EcdsaP1363Wycheproof,
    ecdhVectors = p256EcdhWycheproof,
    ecdhPublicKeyHeaders = listOf(""),
)
