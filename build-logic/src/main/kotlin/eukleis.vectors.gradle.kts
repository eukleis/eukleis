// Compiles the test vector files that a module lists in its `testVectors` block into the tests.
// Tests read the cases through the `VectorFile` class of the testkit module.

import dev.eukleis.buildlogic.vectors.GenerateTestVectors
import dev.eukleis.buildlogic.vectors.TestVectorsExtension

plugins {
    id("eukleis.multiplatform")
}

val testVectors = extensions.create<TestVectorsExtension>("testVectors")
testVectors.directory.convention(isolated.rootProject.projectDirectory.dir("vectors"))
testVectors.packageName.convention("dev.eukleis.${project.name}")

val generateTestVectors = tasks.register<GenerateTestVectors>("generateTestVectors") {
    description = "Converts the test vector files of this module to Kotlin for commonTest."
    specs.set(testVectors.specs)
    packageName.set(testVectors.packageName)
    outputDirectory.set(layout.buildDirectory.dir("generated/testVectors/commonTest/kotlin"))
}

kotlin {
    sourceSets {
        commonTest {
            kotlin.srcDir(generateTestVectors)
        }
    }
}
