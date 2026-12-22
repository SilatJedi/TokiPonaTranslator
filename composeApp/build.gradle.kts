import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    // Android library: the app itself (MainActivity, manifest) is in :androidApp
    android {
        namespace = "com.madsonnoir.tokipona.shared"
        // 37.1: the Compose 1.13 Android libraries require it
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = 26
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        androidResources { enable = true } // Compose resources (fonts, glyph data, dictionary) ship as Android resources
    }
    jvm("desktop")
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("composeApp")
        browser {
            commonWebpackConfig { outputFileName = "composeApp.js" }
        }
        binaries.executable()
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        val desktopMain by getting
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(project(":sitelen"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        // Compose's desktop artifacts (pulled in by commonMain's ui/foundation) now carry every OS's native
        // binaries; packaging drops the ones a target doesn't need, so no compose.desktop.currentOs here
        desktopMain.dependencies {
            implementation(libs.kotlinx.coroutines.swing)
        }
        // UI tests: ./gradlew :composeApp:desktopTest (headless, on the JVM)
        getByName("desktopTest") {
            dependencies {
                implementation(libs.compose.ui.test.junit4)
            }
        }
    }
}

compose.resources {
    packageOfResClass = "com.madsonnoir.tokipona.resources"
    publicResClass = false
}


compose.desktop {
    application {
        mainClass = "com.madsonnoir.tokipona.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "TokiPonaTranslator"
            // the release workflow passes the tag's version (v1.2.0 -> -PappVersion=1.2.0); local builds use 1.0.0
            packageVersion = providers.gradleProperty("appVersion").getOrElse("1.0.0")
            // "ilo ante pi toki pona" in sitelen sitelen
            macOS { iconFile.set(project.file("icons/icon.icns")) }
            windows { iconFile.set(project.file("icons/icon.ico")) }
            linux { iconFile.set(project.file("icons/icon.png")) }
        }
    }
}

// Help screenshots: drives the real app and saves the pictures the Help screen shows, one set per platform
// (mobile, desktop, web) in src/commonMain/composeResources/files/help/. CI runs it on every push to main and commits
// what changed; pictures whose inputs haven't changed are skipped.
//   ./gradlew :composeApp:helpScreenshots                 only what's needed
//   ./gradlew :composeApp:helpScreenshots -Pforce=true    every picture
tasks.register<Test>("helpScreenshots") {
    group = "documentation"
    description = "Makes the Help screen's screenshots from the real app."
    val desktopTest = tasks.named<Test>("desktopTest")
    testClassesDirs = desktopTest.get().testClassesDirs
    classpath = desktopTest.get().classpath
    filter { includeTestsMatching("com.madsonnoir.tokipona.help.HelpScreenshots") }
    systemProperty("help.screenshots", layout.projectDirectory.dir("src/commonMain/composeResources/files/help").asFile.absolutePath)
    // the script fingerprints the app's sources from here, to skip pictures whose inputs haven't changed
    systemProperty("help.root", rootProject.layout.projectDirectory.asFile.absolutePath)
    systemProperty("help.force", providers.gradleProperty("force").getOrElse("false")) // -Pforce=true remakes them all
    outputs.upToDateWhen { false } // the script decides per picture what needs making
}

// Witness Tests: the real app driven at human speed for visual QA.
//   ./gradlew :composeApp:witness               cases not yet passed (new or failed); passes are kept in witness-ledger.txt
//   ./gradlew :composeApp:witness -Pall=true    every case
//   ./gradlew :composeApp:witness -Pcase=typing one case (ids: typing, debounce, swap, detect, layouts, options, export, longtap, gallery, colors)
tasks.register<JavaExec>("witness") {
    group = "verification"
    description = "Runs the app under scripted automation for visual QA (Witness Tests)."
    val test = kotlin.jvm("desktop").compilations.getByName("test")
    dependsOn(test.compileAllTaskName)
    classpath(test.output.allOutputs, test.runtimeDependencyFiles)
    mainClass.set("com.madsonnoir.tokipona.witness.WitnessKt")
    args(providers.gradleProperty("case").getOrElse(""), providers.gradleProperty("all").getOrElse("false"))
    systemProperty("witness.ledger", layout.projectDirectory.file("witness-ledger.txt").asFile.absolutePath)
    systemProperty("witness.report", layout.buildDirectory.file("witness-report.md").get().asFile.absolutePath)
}
