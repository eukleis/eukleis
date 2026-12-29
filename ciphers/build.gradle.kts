plugins {
    id("eukleis.library")
}

description = "AES-256-GCM, ChaCha20-Poly1305 and XChaCha20-Poly1305 in pure Kotlin"

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on ciphers alone can call randomBytes of core. A
            // caller of encrypt makes the nonce with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
