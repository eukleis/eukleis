plugins {
    id("eukleis.coverage")
}

// The modules that `./gradlew :koverHtmlReport` and `:koverXmlReport` cover.
dependencies {
    kover(project(":core"))
    kover(project(":hashes"))
    kover(project(":curves"))
    kover(project(":ciphers"))
}
