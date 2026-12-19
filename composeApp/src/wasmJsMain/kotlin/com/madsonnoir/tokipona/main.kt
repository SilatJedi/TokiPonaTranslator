package com.madsonnoir.tokipona

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

/** Web entry point: draws the app into the page element with id "composeApp" (see index.html). */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "composeApp") { App() }
}
