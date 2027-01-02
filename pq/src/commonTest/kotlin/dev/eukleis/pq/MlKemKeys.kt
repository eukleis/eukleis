package dev.eukleis.pq

import dev.eukleis.testkit.VectorFile

/** What the shared tests of the keys need of a parameter set: its functions in the public API. */
internal class MlKemKeys<K : MlKemPublicKey>(
    /** The name in the texts of the library. */
    val name: String,
    val generate: () -> MlKemPrivateKey<K>,
    val fromSeed: (ByteArray) -> MlKemPrivateKey<K>,
    val publicKeyFromBytes: (ByteArray) -> K,
    val publicKeySize: Int,
    val ciphertextSize: Int,
    /** The vectors of Wycheproof with a seed, a ciphertext and its shared secret. */
    val vectors: VectorFile,
) {
    /** A private key that is the same in each call. */
    fun privateKey(): MlKemPrivateKey<K> = fromSeed(ByteArray(64) { it.toByte() })
}

// The sizes are those of table 3 of FIPS 203.

internal val mlKem512Keys = MlKemKeys(
    name = "ML-KEM-512",
    generate = MlKem512.PrivateKey::generate,
    fromSeed = MlKem512.PrivateKey::fromSeed,
    publicKeyFromBytes = MlKem512.PublicKey::fromBytes,
    publicKeySize = 800,
    ciphertextSize = 768,
    vectors = mlKem512Wycheproof,
)

internal val mlKem768Keys = MlKemKeys(
    name = "ML-KEM-768",
    generate = MlKem768.PrivateKey::generate,
    fromSeed = MlKem768.PrivateKey::fromSeed,
    publicKeyFromBytes = MlKem768.PublicKey::fromBytes,
    publicKeySize = 1184,
    ciphertextSize = 1088,
    vectors = mlKem768Wycheproof,
)

internal val mlKem1024Keys = MlKemKeys(
    name = "ML-KEM-1024",
    generate = MlKem1024.PrivateKey::generate,
    fromSeed = MlKem1024.PrivateKey::fromSeed,
    publicKeyFromBytes = MlKem1024.PublicKey::fromBytes,
    publicKeySize = 1568,
    ciphertextSize = 1568,
    vectors = mlKem1024Wycheproof,
)
