plugins {
    id("eukleis.library")
}

description = "Shared byte helpers, constant-time comparison and secure random for Eukleis"

kotlin {
    sourceSets {
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
