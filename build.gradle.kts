// Top-level build script.
// Plugins are declared here but NOT applied (apply false).
// Each module opt-in via its own build.gradle.kts.
plugins {
    alias(libs.plugins.android.application)  apply false
    alias(libs.plugins.kotlin.android)       apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
