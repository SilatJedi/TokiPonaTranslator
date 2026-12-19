// The Android app: just the entry point (MainActivity), manifest and Android resources.
// Everything else - UI, ViewModel, platform code - comes from :composeApp. AGP 9 builds the Kotlin itself.
plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.madsonnoir.tokipona"
    // 37.1: the Compose 1.13 Android libraries require it
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "com.madsonnoir.tokipona"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
        // device tests: ./gradlew :androidApp:connectedDebugAndroidTest (needs an emulator or a phone)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.androidx.activity.compose)

    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest) // lets the test rule start a Compose activity
}
