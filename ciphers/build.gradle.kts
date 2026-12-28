plugins {
    id("eukleis.library")
}

description = "AES-256-GCM, ChaCha20-Poly1305 and XChaCha20-Poly1305 in pure Kotlin"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
