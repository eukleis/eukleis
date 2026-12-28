plugins {
    id("eukleis.library")
}

description = "Shared byte helpers, constant-time comparison and secure random for Eukleis"

kotlin {
    sourceSets {
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
        jvmTest.dependencies {
            // OptInTest compiles code that calls core without the opt-in, and expects an error.
            implementation(kotlin("compiler-embeddable"))
        }
    }
}

kover {
    currentProject {
        instrumentation {
            // The compiler that OptInTest runs fails when the coverage agent adds fields to its classes.
            excludedClasses.add("org.jetbrains.kotlin.*")
        }
    }
}
