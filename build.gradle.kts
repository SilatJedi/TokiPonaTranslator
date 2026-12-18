plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
}

// Every module's tests read the app's bundled data (dictionary, sitelen sitelen glyphs) from the source tree,
// and support snapshot updates: ./gradlew jvmTest -PupdateSnapshots=true
subprojects {
    tasks.withType<Test>().configureEach {
        val appFiles = rootProject.file("composeApp/src/commonMain/composeResources/files")
        systemProperty("app.resources", appFiles.absolutePath)
        inputs.dir(appFiles)
        systemProperty("snapshots.update", providers.gradleProperty("updateSnapshots").getOrElse("false"))
        inputs.files(project.fileTree("src/jvmTest/snapshots"))
    }
}
