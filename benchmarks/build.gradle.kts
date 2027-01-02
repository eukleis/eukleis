import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("eukleis.multiplatform")
}

description = "Measures the speed of the other modules, and whether times depend on a secret. Not published."

// The arithmetic of curves is internal, and only code of the same module can call it. So this
// module compiles a copy of the sources of curves in place of a dependency on it.
val copyCurvesSources = tasks.register<Sync>("copyCurvesSources") {
    from(isolated.rootProject.projectDirectory.dir("curves/src/commonMain/kotlin"))
    into(layout.buildDirectory.dir("generated/curves/commonMain/kotlin"))
}

kotlin {
    jvm {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        mainRun {
            mainClass = "dev.eukleis.benchmarks.MainKt"
        }
    }
    js {
        binaries.executable()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        binaries.executable()
    }
    for (target in listOf(macosArm64(), linuxX64(), linuxArm64())) {
        target.binaries.executable {
            entryPoint = "dev.eukleis.benchmarks.main"
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(copyCurvesSources)
            dependencies {
                implementation(project(":ciphers"))
                implementation(project(":core"))
                implementation(project(":hashes"))
                implementation(project(":pq"))
            }
        }
    }
}
