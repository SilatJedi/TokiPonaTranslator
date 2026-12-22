package com.madsonnoir.tokipona

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Image

/** The window and taskbar icon: "ilo ante pi toki pona" in sitelen sitelen (desktopMain/resources/app_icon.png). */
private val appIcon by lazy {
    val bytes = checkNotNull(object {}.javaClass.getResourceAsStream("/app_icon.png")) { "app_icon.png is missing" }.use { it.readBytes() }
    BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
}

/** Desktop entry point: one window with the app in it. */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Toki Pona Translator",
        icon = appIcon,
        state = rememberWindowState(width = 480.dp, height = 820.dp),
    ) { App() }
}
