package com.madsonnoir.tokipona

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

/** Desktop entry point: one window with the app in it. */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Toki Pona Translator",
        state = rememberWindowState(width = 480.dp, height = 820.dp),
    ) { App() }
}
