plugins {
    // Gives the root project a `check` task.
    base
    id("eukleis.coverage")
    id("eukleis.detekt")
}

// Each module checks its own sources. This is the rest of the Kotlin code.
detekt {
    source.setFrom(
        "build-logic/src",
        fileTree(".") {
            include("*.gradle.kts", "*/*.gradle.kts")
        },
    )
}

// The modules that `./gradlew :koverHtmlReport` and `:koverXmlReport` cover.
dependencies {
    kover(project(":core"))
    kover(project(":hashes"))
    kover(project(":curves"))
    kover(project(":ciphers"))
    kover(project(":pq"))
}

// `build-logic` is a build of its own, so `./gradlew check` does not reach its tests by name.
tasks.named("check") {
    dependsOn(gradle.includedBuild("build-logic").task(":check"))
}
