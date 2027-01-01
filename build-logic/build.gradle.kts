plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.detekt.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kover.gradle.plugin)
    implementation(libs.maven.publish.plugin)

    testImplementation(libs.junit)
}

tasks.test {
    // PinnedVectorsTest reads the vector files and the checksums in vectors/SOURCES.md.
    inputs.dir("../vectors").withPropertyName("vectors").withPathSensitivity(PathSensitivity.RELATIVE)
}
