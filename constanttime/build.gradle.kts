import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    // Not applied, because Valgrind needs a program for Linux and no other target. This line gives
    // the script the Kotlin plugin, in the version of the other modules.
    id("eukleis.multiplatform") apply false
}

apply(plugin = "org.jetbrains.kotlin.multiplatform")
apply(plugin = "eukleis.detekt")

description = "Runs the code that handles secrets, for a check with Valgrind. Not published."

// The arithmetic of curves is internal. So are the versions of SHA-256 in hashes and of each cipher in
// ciphers, and the functions of pq that take the random bytes as an argument. Only code of the same
// module can call them. So this module compiles a copy of the sources of these modules in place of a
// dependency on them.
val copiedModules = listOf("hashes", "ciphers", "curves", "pq")
val copyCommonSources = tasks.register<Sync>("copyCommonSources") {
    val root = isolated.rootProject.projectDirectory
    from(copiedModules.map { root.dir("$it/src/commonMain/kotlin") })
    into(layout.buildDirectory.dir("generated/commonMain/kotlin"))
}
val copyLinuxSources = tasks.register<Sync>("copyLinuxSources") {
    val root = isolated.rootProject.projectDirectory
    // Not every module has both folders, and a missing one adds nothing.
    from(copiedModules.flatMap { listOf(root.dir("$it/src/word64Main/kotlin"), root.dir("$it/src/nativeMain/kotlin")) })
    into(layout.buildDirectory.dir("generated/linuxMain/kotlin"))
}

configure<KotlinMultiplatformExtension> {
    for (target in listOf(linuxX64(), linuxArm64())) {
        for ((name, module) in mapOf("aes" to "ciphers", "chacha" to "ciphers", "sha256" to "hashes")) {
            val folder = isolated.rootProject.projectDirectory.dir("$module/src/nativeInterop/cinterop")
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
        }
    }
    // The Kotlin plugin makes this source set after it has read this script.
    sourceSets.matching { it.name == "linuxMain" }.configureEach {
        kotlin.srcDir(copyLinuxSources)
    }
}
