package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.Dictionary
import java.io.File

/** Loads the dictionary from the source tree (the app loads the same files as resources). */
object TestDictionary {
    fun install() {
        if (Dictionary.isLoaded) return
        val dir = File("src/commonMain/composeResources/files/dictionary")
        Dictionary.install(Dictionary.FILES.associateWith { File(dir, it).readText() })
    }
}
