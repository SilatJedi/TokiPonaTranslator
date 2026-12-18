import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm("desktop")
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        moduleName = "composeApp"
        browser {
            commonWebpackConfig { outputFileName = "composeApp.js" }
        }
        binaries.executable()
    }
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        val desktopMain by getting
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
        // UI tests: ./gradlew :composeApp:desktopTest (headless, on the JVM)
        val desktopTest by getting {
            dependencies {
                implementation(compose.desktop.uiTestJUnit4)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

compose.resources {
    packageOfResClass = "com.madsonnoir.tokipona.resources"
    publicResClass = false
}

android {
    namespace = "com.madsonnoir.tokipona"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.madsonnoir.tokipona"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

compose.desktop {
    application {
        mainClass = "com.madsonnoir.tokipona.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "TokiPonaTranslator"
            packageVersion = "1.0.0"
        }
    }
}

// Witness Tests: the real app driven at human speed for visual QA.
//   ./gradlew :composeApp:witness               cases not yet passed (new or failed); passes are kept in witness-ledger.txt
//   ./gradlew :composeApp:witness -Pall=true    every case
//   ./gradlew :composeApp:witness -Pcase=typing one case (ids: typing, debounce, swap, detect, layouts, options, export, longtap, gallery)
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

// Snapshot tests (src/desktopTest/snapshots): accept intended changes with
//   ./gradlew :composeApp:desktopTest -PupdateSnapshots=true
tasks.named<Test>("desktopTest") {
    systemProperty("snapshots.update", providers.gradleProperty("updateSnapshots").getOrElse("false"))
    inputs.dir("src/desktopTest/snapshots")
}
