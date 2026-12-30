import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    // Not applied, because Valgrind needs a program for Linux and no other target. This line gives
    // the script the Kotlin plugin, in the version of the other modules.
    id("eukleis.multiplatform") apply false
}

apply(plugin = "org.jetbrains.kotlin.multiplatform")

description = "Runs the code that handles secrets, for a check with Valgrind. Not published."

// The arithmetic of curves is internal, and only code of the same module can call it. So this
// module compiles a copy of the sources of curves in place of a dependency on it.
val copyCurvesSources = tasks.register<Sync>("copyCurvesSources") {
    from(isolated.rootProject.projectDirectory.dir("curves/src/commonMain/kotlin"))
    into(layout.buildDirectory.dir("generated/curves/commonMain/kotlin"))
}

configure<KotlinMultiplatformExtension> {
    for (target in listOf(linuxX64(), linuxArm64())) {
        target.binaries.executable {
            entryPoint = "dev.eukleis.constanttime.main"
            // With debug information, Valgrind names the function and the line of each report, for
            // inlined functions too. The list of accepted reports needs these names.
            freeCompilerArgs += "-g"
        }
    }

    compilerOptions {
        allWarningsAsErrors.set(true)
    }

    sourceSets.named("commonMain") {
        kotlin.srcDir(copyCurvesSources)
        dependencies {
            implementation(project(":ciphers"))
            implementation(project(":core"))
            implementation(project(":hashes"))
        }
    }
}
