plugins {
    id("eukleis.library")
}

description = "SHA-256, HMAC-SHA256 and HKDF-SHA256 in pure Kotlin"

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on hashes alone can call equalBytes of core. A
            // caller compares an HMAC tag with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
