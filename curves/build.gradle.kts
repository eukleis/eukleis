plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "ECDSA and ECDH on secp256k1 and P-256, BIP-340 Schnorr, X25519, and Ed25519, in pure Kotlin"

testVectors {
    csv("bip340", "bip-340/test-vectors.csv") {
        idColumn = "index"
    }
    rsp("nistP256KeyPairs", "nist-cavp/KeyPair.rsp") {
        // The line [P-256] stands above the key pairs of that curve. It has no value.
        where("P-256", "")
    }
    wycheproof("secp256k1EcdhWycheproof", "wycheproof/ecdh_secp256k1_test.json")
    // The public keys are in the encoding of SEC 1, which is the one that curves reads. In
    // ecdh_secp256r1_test.json the same keys are in ASN.1. Wycheproof has no file for secp256k1
    // with keys in SEC 1, so the tests take the keys above out of their ASN.1 structure.
    wycheproof("p256EcdhWycheproof", "wycheproof/ecdh_secp256r1_ecpoint_test.json")

    wycheproof("secp256k1EcdsaDerWycheproof", "wycheproof/ecdsa_secp256k1_sha256_test.json")
    wycheproof("secp256k1EcdsaP1363Wycheproof", "wycheproof/ecdsa_secp256k1_sha256_p1363_test.json")
    wycheproof("secp256k1EcdsaBitcoinWycheproof", "wycheproof/ecdsa_secp256k1_sha256_bitcoin_test.json")
    wycheproof("p256EcdsaDerWycheproof", "wycheproof/ecdsa_secp256r1_sha256_test.json")
    wycheproof("p256EcdsaP1363Wycheproof", "wycheproof/ecdsa_secp256r1_sha256_p1363_test.json")
    jsonLists("tinySecp256k1Ecdsa", "tiny-secp256k1/ecdsa.json")
    rsp("p256Rfc6979", "rfc/rfc6979-p256-sha256.rsp")
    rsp("p256Rfc6979Rejection", "cctv/rfc6979-p256-rejection.rsp")

    wycheproof("x25519Wycheproof", "wycheproof/x25519_test.json")
    rsp("rfc7748X25519", "rfc/rfc7748-x25519.rsp") {
        where("Function", "X25519")
    }
    rsp("rfc7748Iterations", "rfc/rfc7748-x25519.rsp") {
        // The file also has the result after 1,000,000 rounds, which takes too long on JS and Wasm.
        where("Iterations", "1", "1000")
    }
    rsp("rfc7748DiffieHellman", "rfc/rfc7748-x25519.rsp") {
        where("Function", "Diffie-Hellman")
    }

    rsp("rfc8032Ed25519", "rfc/rfc8032-ed25519.rsp")
    wycheproof("ed25519Wycheproof", "wycheproof/ed25519_test.json")
    jsonLists("ed25519Speccheck", "ed25519-speccheck/cases.json")
    jsonLists("ed25519Cctv", "cctv/ed25519/ed25519vectors.json")

    // Not published files: modular_arithmetic.py, curve_points.py, ecdsa.py, schnorr.py and
    // edwards.py in the same folder write them.
    for ((name, path) in listOf(
        "modularNumbers" to "modular-numbers.csv",
        "modularPairs" to "modular-pairs.csv",
        "modularLimbs" to "modular-limbs.csv",
        "pointSums" to "point-sums.csv",
        "pointMultiples" to "point-multiples.csv",
        "pointDoubleMultiples" to "point-double-multiples.csv",
        "ecdsaSignatures" to "ecdsa-signatures.csv",
        "ecdsaNonces" to "ecdsa-nonces.csv",
        "ecdsaRecoveries" to "ecdsa-recoveries.csv",
        "schnorrSignatures" to "schnorr-signatures.csv",
        "edwardsSums" to "edwards-sums.csv",
        "edwardsMultiples" to "edwards-multiples.csv",
        "edwardsDoubleMultiples" to "edwards-double-multiples.csv",
        "edwardsEncodings" to "edwards-encodings.csv",
        "edwardsScalars" to "edwards-scalars.csv",
        "edwardsSignatures" to "edwards-signatures.csv",
    )) {
        csv(name, path) {
            file = layout.projectDirectory.file("src/commonTest/vectors/$path")
        }
    }
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on curves alone can call equalBytes of core and
            // hkdfSha256 of hashes. A caller compares private keys with the first, and derives
            // keys from an ECDH result with the second.
            api(project(":core"))
            api(project(":hashes"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
