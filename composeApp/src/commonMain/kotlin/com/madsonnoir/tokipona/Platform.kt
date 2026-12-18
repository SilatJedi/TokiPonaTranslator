package com.madsonnoir.tokipona

import androidx.compose.ui.text.font.FontFamily

/** Builds a FontFamily from raw font bytes (the bundled sitelen pona font). */
expect fun fontFamilyFromBytes(bytes: ByteArray): FontFamily

/** Opens the platform share sheet (desktop: copies to the clipboard). Returns a short status line. */
expect fun shareText(text: String): String

/** Encodes a bitmap as PNG bytes. */
expect fun encodePng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray

/** Shares a PNG (plus a text caption) via the share sheet; desktop saves it to Pictures. Returns a status line. */
expect fun shareImage(png: ByteArray, caption: String): String

/** Puts the PNG on the system clipboard (with [caption] as a text fallback where supported). */
expect fun copyImage(png: ByteArray, caption: String): String

/** Small persistent key/value settings (SharedPreferences / java.util.prefs / NSUserDefaults). */
expect fun loadSetting(key: String): String?
expect fun saveSetting(key: String, value: String)
