// Static analysis with detekt, as a part of `check`.
// The root project, constanttime and every multiplatform module apply it.

import dev.detekt.gradle.Detekt

plugins {
    base
    id("dev.detekt")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
}

// Test vectors turned into Kotlin, and copies of the sources of other modules.
val generated = layout.buildDirectory.get().asFile

tasks.withType<Detekt>().configureEach {
    exclude { it.file.startsWith(generated) }
}

tasks.named("check") {
    dependsOn(tasks.withType<Detekt>())
}
