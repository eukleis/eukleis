plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "ECDSA and ECDH on secp256k1 and P-256, and BIP-340 Schnorr, in pure Kotlin"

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

    // Not published files: modular_arithmetic.py and curve_points.py in the same folder write them.
    for ((name, path) in listOf(
        "modularNumbers" to "modular-numbers.csv",
        "modularPairs" to "modular-pairs.csv",
        "modularLimbs" to "modular-limbs.csv",
        "pointSums" to "point-sums.csv",
        "pointMultiples" to "point-multiples.csv",
        "pointDoubleMultiples" to "point-double-multiples.csv",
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
