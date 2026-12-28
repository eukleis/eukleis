plugins {
    id("eukleis.library")
}

description = "SHA-256, HMAC-SHA256 and HKDF-SHA256 in pure Kotlin"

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
