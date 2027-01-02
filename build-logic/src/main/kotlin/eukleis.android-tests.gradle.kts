// A module with code that runs only on Android, and its tests. CI has no Android, so
// testkit/test-on-android.sh runs them there.

plugins {
    id("eukleis.multiplatform")
}

// The classes of the JVM tests and all that they call, in one file. Android has its own Conscrypt.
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
