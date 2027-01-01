import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "AES-256-GCM, ChaCha20-Poly1305 and XChaCha20-Poly1305 in Kotlin, with the AES instructions and the vectors of the processor on native targets"

testVectors {
    rsp("rfc8439ChaCha20Block", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20 block")
    }
    rsp("rfc8439ChaCha20", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20")
    }
    rsp("rfc8439Poly1305", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "Poly1305")
    }
    rsp("rfc8439Poly1305Key", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "Poly1305 key")
    }
    rsp("draftHChaCha20", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "HChaCha20")
    }
    rsp("draftXChaCha20", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "XChaCha20")
    }
    rsp("rfc8439ChaCha20Poly1305", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20-Poly1305")
    }
    rsp("draftXChaCha20Poly1305", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "XChaCha20-Poly1305")
    }
    wycheproof("chaCha20Poly1305Wycheproof", "wycheproof/chacha20_poly1305_test.json")
    wycheproof("xChaCha20Poly1305Wycheproof", "wycheproof/xchacha20_poly1305_test.json")
    rsp("aes256GfSbox", "nist-cavp/ECBGFSbox256.rsp")
    rsp("aes256KeySbox", "nist-cavp/ECBKeySbox256.rsp")
    rsp("aes256VarKey", "nist-cavp/ECBVarKey256.rsp")
    rsp("aes256VarTxt", "nist-cavp/ECBVarTxt256.rsp")
    // Not a published file: ghash.py in the same folder computes the results.
    csv("ghashResults", "ghash.csv") {
        file = layout.projectDirectory.file("src/commonTest/vectors/ghash.csv")
    }
    for ((name, path) in mapOf("aes256GcmEncrypt" to "gcmEncryptExtIV256.rsp", "aes256GcmDecrypt" to "gcmDecrypt256.rsp")) {
        rsp(name, "nist-cavp/$path") {
            // The nonces of the other cases have one byte, and Aes256Gcm refuses them.
            where("IVlen", "96", "1024")
            where("Taglen", "128")
        }
    }
    wycheproof("aes256GcmWycheproof", "wycheproof/aes_gcm_test.json") {
        where("keySize", "256")
    }
}

kotlin {
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            // The targets that compute with 64-bit numbers at full speed: all but JS
            group("word64") {
                withJvm()
                withNative()
                withWasmJs()
            }
        }
    }

    // The C code in src/nativeInterop/cinterop: aes.h uses the AES instructions of the processor, and
    // chacha.h its vectors. A .def file has the functions that Kotlin calls. Those in
    // src/nativeTest/cinterop are for tests only.
    for (target in listOf(linuxX64(), linuxArm64(), macosArm64(), iosArm64(), iosSimulatorArm64())) {
        for (name in listOf("aes", "chacha")) {
            target.compilations.getByName("main").cinterops.create(name) {
                includeDirs("src/nativeInterop/cinterop")
            }
        }
        for (name in listOf("leftovers", "poly1305")) {
            target.compilations.getByName("test").cinterops.create(name) {
                definitionFile = layout.projectDirectory.file("src/nativeTest/cinterop/$name.def")
                includeDirs("src/nativeInterop/cinterop")
            }
        }
    }

    compilerOptions {
        // Without it, the compiler warns that an expected class is a Beta feature. Word is one.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on ciphers alone can call randomBytes of core. A
            // caller of encrypt makes the nonce with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
        jvmTest.dependencies {
            // The cipher that Android has as part of the system. The tests of AndroidAesGcm use it.
            implementation(libs.conscrypt)
        }
    }
}

// The classes of the JVM tests and all that they call, in one file. test-on-android.sh runs them on
// Android, which has its own Conscrypt.
tasks.register<Zip>("androidTestClasses") {
    val tests = kotlin.jvm().compilations.getByName("test")
    val classes = files(tests.output.allOutputs, tests.runtimeDependencyFiles)
    dependsOn(classes)
    from({ classes.map { if (it.isFile) zipTree(it) else it } })
    include("**/*.class")
    exclude("org/conscrypt/**", "META-INF/**")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    destinationDirectory = layout.buildDirectory.dir("android")
    archiveFileName = "classes.jar"
}
