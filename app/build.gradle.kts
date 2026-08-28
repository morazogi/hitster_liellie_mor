plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

android {
    namespace   = "com.hitstar.lielliemor"
    compileSdk  = 34

    defaultConfig {
        applicationId = "com.hitstar.lielliemor"
        minSdk        = 26
        targetSdk     = 34
        versionCode   = 1
        versionName   = "1.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        // Must match the Compose compiler version paired with kotlin 1.9.24
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // ── Spotify App Remote SDK (local AAR — not on Maven Central) ──────────────
    // Download spotify-app-remote-release-0.8.0.aar from:
    // https://github.com/spotify/android-sdk/releases
    // and place it in the project-root /libs/ directory.
    implementation(files("../libs/spotify-app-remote-release-0.8.0.aar"))
    implementation(libs.gson) // Required transitive dependency of the Spotify SDK

    // ── AndroidX Core ──────────────────────────────────────────────────────────
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // ── Jetpack Compose (BOM governs all compose artifact versions) ────────────
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // ── Lifecycle ──────────────────────────────────────────────────────────────
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    // ── Navigation ─────────────────────────────────────────────────────────────
    implementation(libs.navigation.compose)

    // ── CameraX ────────────────────────────────────────────────────────────────
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)

    // ── ML Kit Barcode Scanning ────────────────────────────────────────────────
    // Bundled model variant: no runtime download needed, works fully offline.
    implementation(libs.mlkit.barcode)

    // ── Kotlin Serialization ───────────────────────────────────────────────────
    implementation(libs.kotlinx.serialization.json)

    // ── Runtime Permission Handling ────────────────────────────────────────────
    implementation(libs.accompanist.permissions)
}
