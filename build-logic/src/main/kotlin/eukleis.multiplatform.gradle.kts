// Targets and compiler settings shared by every module, published or not.

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

group = "dev.eukleis"
version = providers.gradleProperty("eukleis.version").get()

kotlin {
    explicitApi()

    // Android apps consume this target too, so stay on Java 11 bytecode and APIs.
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.add("-Xjdk-release=11")
        }
    }

    js {
        nodejs {
            testTask {
                useMocha {
                    // The default is 2 s. A multiplication of a point takes some milliseconds on
                    // JS, and one test makes hundreds of them.
                    timeout = "60s"
                }
            }
        }
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
    }

    linuxX64()
    linuxArm64()
    macosArm64()
    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        allWarningsAsErrors.set(true)
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
