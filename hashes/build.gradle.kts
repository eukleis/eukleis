import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "SHA-256, SHA-512, SHA-3, SHAKE, Keccak-256, HMAC-SHA256 and HKDF-SHA256 in pure Kotlin"

testVectors {
    rsp("sha256ShortMsg", "nist-cavp/SHA256ShortMsg.rsp")
    rsp("sha256LongMsg", "nist-cavp/SHA256LongMsg.rsp")
    rsp("sha256Monte", "nist-cavp/SHA256Monte.rsp")
    rsp("sha512ShortMsg", "nist-cavp/SHA512ShortMsg.rsp")
    rsp("sha512LongMsg", "nist-cavp/SHA512LongMsg.rsp")
    rsp("sha512Monte", "nist-cavp/SHA512Monte.rsp")
    rsp("hmacSha256Rfc4231", "rfc/rfc4231-hmac-sha256.rsp")
    wycheproof("hmacSha256Wycheproof", "wycheproof/hmac_sha256_test.json")
    rsp("hkdfSha256Rfc5869", "rfc/rfc5869-hkdf-sha256.rsp")
    wycheproof("hkdfSha256Wycheproof", "wycheproof/hkdf_sha256_test.json")
    for (size in listOf(224, 256, 384, 512)) {
        rsp("sha3_${size}ShortMsg", "nist-cavp/SHA3_${size}ShortMsg.rsp")
        rsp("sha3_${size}Monte", "nist-cavp/SHA3_${size}Monte.rsp")
    }
    rsp("sha3_512LongMsg", "nist-cavp/SHA3_512LongMsg.rsp")
    rsp("keccak256ShortMsg", "keccak-team/keccak256.rsp")
    for (size in listOf(128, 256)) {
        rsp("shake${size}ShortMsg", "nist-cavp/SHAKE${size}ShortMsg.rsp")
        rsp("shake${size}VariableOut", "nist-cavp/SHAKE${size}VariableOut.rsp")
        rsp("shake${size}Monte", "nist-cavp/SHAKE${size}Monte.rsp")
        rsp("shake${size}Examples", "nist-examples/shake$size.rsp")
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

    compilerOptions {
        // Without it, the compiler warns that an expected class is a Beta feature. KeccakState is one.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on hashes alone can call equalBytes of core. A
            // caller compares an HMAC tag with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
