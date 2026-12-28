// A published module: shared targets, API dump checks, coverage and Maven Central metadata.

plugins {
    id("eukleis.multiplatform")
    id("org.jetbrains.kotlinx.kover")
    id("com.vanniktech.maven.publish")
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {
        filters {
            exclude {
                // The files under `api/` then list what a user can call without an opt-in. A helper
                // of the modules that lacks this marker shows up there, and `checkKotlinAbi` fails.
                annotatedWith.add("dev.eukleis.core.InternalEukleisApi")
            }
        }
    }
}

val repository = providers.gradleProperty("eukleis.repository").get()
val artifact = if (project.name == "bundle") "eukleis" else "eukleis-${project.name}"

mavenPublishing {
    publishToMavenCentral()

    // Signing keys exist only in the release job, so local publishing works without them.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) {
        signAllPublications()
    }

    coordinates(project.group.toString(), artifact, project.version.toString())

    pom {
        name.set(artifact)
        description.set(provider { project.description })
        url.set("https://eukleis.dev")
        licenses {
            license {
                name.set("MIT")
                url.set("https://opensource.org/license/mit")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("eukleis")
                name.set("The Eukleis authors")
                url.set("https://github.com/eukleis")
            }
        }
        scm {
            url.set("https://github.com/$repository")
            connection.set("scm:git:https://github.com/$repository.git")
            developerConnection.set("scm:git:ssh://git@github.com/$repository.git")
        }
    }
}
