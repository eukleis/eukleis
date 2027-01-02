plugins {
    id("eukleis.library")
}

description = "Every Eukleis module in one dependency"

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(project(":hashes"))
            api(project(":curves"))
            api(project(":ciphers"))
            api(project(":pq"))
        }
    }
}
