plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "ECDSA and ECDH on secp256k1 and P-256, and BIP-340 Schnorr, in pure Kotlin"

// Not published files: modular_arithmetic.py in the same folder writes them.
testVectors {
    for ((name, path) in listOf(
        "modularNumbers" to "modular-numbers.csv",
        "modularPairs" to "modular-pairs.csv",
        "modularLimbs" to "modular-limbs.csv",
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
