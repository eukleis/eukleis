import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    // Not applied, because Valgrind needs a program for Linux and no other target. This line gives
    // the script the Kotlin plugin, in the version of the other modules.
    id("eukleis.multiplatform") apply false
}

apply(plugin = "org.jetbrains.kotlin.multiplatform")
apply(plugin = "eukleis.detekt")

description = "Runs the code that handles secrets, for a check with Valgrind. Not published."

// The arithmetic of curves is internal, and so are the versions of each cipher in ciphers, and the
// functions of pq that take the random bytes as an argument. Only code of the same module can call
// them. So this module compiles a copy of the sources of these modules in place of a dependency on
// them.
val copyCommonSources = tasks.register<Sync>("copyCommonSources") {
    val root = isolated.rootProject.projectDirectory
    from(listOf("ciphers", "curves", "pq").map { root.dir("$it/src/commonMain/kotlin") })
    into(layout.buildDirectory.dir("generated/commonMain/kotlin"))
}
val copyLinuxSources = tasks.register<Sync>("copyLinuxSources") {
    val root = isolated.rootProject.projectDirectory
    from(root.dir("ciphers/src/word64Main/kotlin"), root.dir("ciphers/src/nativeMain/kotlin"))
    into(layout.buildDirectory.dir("generated/linuxMain/kotlin"))
}

configure<KotlinMultiplatformExtension> {
    for (target in listOf(linuxX64(), linuxArm64())) {
        val folder = isolated.rootProject.projectDirectory.dir("ciphers/src/nativeInterop/cinterop")
        for (name in listOf("aes", "chacha")) {
            target.compilations.getByName("main").cinterops.create(name) {
                definitionFile.set(folder.file("$name.def"))
                includeDirs(folder)
            }
        }
        target.binaries.executable {
            entryPoint = "dev.eukleis.constanttime.main"
            // With debug information, Valgrind names the function and the line of each report, for
            // inlined functions too. The list of accepted reports needs these names.
            freeCompilerArgs += "-g"
        }
    }

    compilerOptions {
        allWarningsAsErrors.set(true)
        // As in ciphers, for its expected class Word.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets.named("commonMain") {
        kotlin.srcDir(copyCommonSources)
        dependencies {
            implementation(project(":core"))
            implementation(project(":hashes"))
        }
    }
    // The Kotlin plugin makes this source set after it has read this script.
    sourceSets.matching { it.name == "linuxMain" }.configureEach {
        kotlin.srcDir(copyLinuxSources)
    }
}
