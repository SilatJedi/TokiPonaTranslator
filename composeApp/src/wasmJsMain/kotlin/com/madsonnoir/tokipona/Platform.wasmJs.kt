@file:OptIn(ExperimentalWasmJsInterop::class) // JsAny is experimental Wasm interop

package com.madsonnoir.tokipona

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font

// Browser build: clipboard and sharing go through the Web APIs, settings through localStorage.
// The JavaScript calls themselves are in JsInterop.wasmJs.kt.

actual fun fontFamilyFromBytes(bytes: ByteArray): FontFamily =
    FontFamily(Font(identity = "sitelen-pona", data = bytes))

actual fun shareText(text: String): String {
    jsCopyText(text)
    return "Copied to clipboard - paste it into your messaging app"
}

actual fun encodePng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray =
    org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap())
        .encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes

/** Uses the system share sheet where the browser has one (phones, Safari); otherwise downloads the PNG. */
actual fun shareImage(png: ByteArray, caption: String): String {
    val bytes = toUint8Array(png)
    val name = "sitelen-sitelen.png"
    return if (jsShareImage(bytes, name, caption)) "Opening share…"
    else {
        jsDownload(bytes, name)
        jsCopyImage(bytes)
        "Picture downloaded and copied - paste it into Messages"
    }
}

actual fun copyImage(png: ByteArray, caption: String): String {
    jsCopyImage(toUint8Array(png))
    return "Picture copied - paste it into Messages"
}

actual fun copyText(text: String): String {
    jsCopyText(text)
    return "Copied"
}

actual fun loadSetting(key: String): String? = runCatching { jsGetItem(key) }.getOrNull()
actual fun saveSetting(key: String, value: String) { runCatching { jsSetItem(key, value) } }

actual fun isTabletDevice(): Boolean = false

actual fun canShareNatively(): Boolean = runCatching { jsCanShareFiles() }.getOrDefault(false)
