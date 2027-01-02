// Each repository list tries Google's mirror of Maven Central first.
// Maven Central itself follows, for anything the mirror does not have yet.
pluginManagement {
    includeBuild("build-logic")
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            name = "GoogleMavenCentralMirror"
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            name = "GoogleMavenCentralMirror"
        }
        mavenCentral()
    }
}

rootProject.name = "eukleis"

// Published as dev.eukleis:eukleis-<name>
include(":core")
include(":hashes")
include(":curves")
include(":ciphers")
include(":pq")

// Published as dev.eukleis:eukleis, pulls in every module above
include(":bundle")

// Not published
include(":testkit")
include(":benchmarks")
include(":constanttime")
