// Helpers shared by the modules' JVM tests: golden-file snapshots and the test dictionary.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    jvm()
    sourceSets {
        jvmMain.dependencies {
            implementation(project(":core"))
            implementation(libs.kotlin.test)
        }
    }
}
