plugins {
    id("eukleis.library")
}

description = "secp256k1 ECDSA, ECDH and BIP-340 Schnorr in pure Kotlin"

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
