plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ai.luna.phone"
    compileSdk = 35
    defaultConfig {
        applicationId = "ai.luna.phone"
        minSdk = 26
        targetSdk = 35
    versionCode = 1
    versionName = "0.1.0"
}

dependencies {
    // On-device inference; model files are selected by the user and remain on-device.
    implementation("com.google.ai.edge.litertlm:litertlm-android:latest.release")
}

