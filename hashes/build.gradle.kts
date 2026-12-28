plugins {
    id("eukleis.library")
}

description = "SHA-256 and HMAC-SHA256 in pure Kotlin"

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
