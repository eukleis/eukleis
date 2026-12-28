plugins {
    id("eukleis.library")
}

description = "AES-256-GCM, ChaCha20-Poly1305 and XChaCha20-Poly1305 in pure Kotlin"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
        jvmTest.dependencies {
            // ExplicitNonceTest compiles code that calls encryptWithNonce without the opt-in, and
            // expects an error.
            implementation(kotlin("compiler-embeddable"))
        }
    }
}

kover {
    currentProject {
        instrumentation {
            // The compiler that ExplicitNonceTest runs fails when the coverage agent adds fields
            // to its classes.
            excludedClasses.add("org.jetbrains.kotlin.*")
        }
    }
}
