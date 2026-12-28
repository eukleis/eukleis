// For the root project: merges the coverage of the modules it lists as `kover` dependencies.
// The root applies Kover through this plugin so that it loads the same Kover as the modules do.

plugins {
    id("org.jetbrains.kotlinx.kover")
}
