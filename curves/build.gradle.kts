plugins {
    id("eukleis.library")
}

description = "secp256k1 ECDSA, ECDH and BIP-340 Schnorr in pure Kotlin"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(project(":hashes"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
