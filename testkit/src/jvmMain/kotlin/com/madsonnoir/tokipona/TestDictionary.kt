package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.Dictionary
import java.io.File

/**
 * The app's bundled data files (`composeApp/src/commonMain/composeResources/files/`), read from the source tree.
 * Gradle passes their location to every test task as the `app.resources` system property.
 */
object AppFiles {
    val dir: File by lazy {
        File(System.getProperty("app.resources") ?: error("app.resources not set: run the tests through Gradle"))
    }

    fun file(name: String) = File(dir, name)
}

/** Loads the dictionary from the source tree (the app loads the same files as resources). */
object TestDictionary {
    fun install() {
        if (Dictionary.isLoaded) return
        Dictionary.install(Dictionary.FILES.associateWith { AppFiles.file("dictionary/$it").readText() })
    }
}
