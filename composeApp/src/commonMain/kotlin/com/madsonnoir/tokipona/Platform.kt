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

/** Puts [text] on the system clipboard. Returns a short status line. */
expect fun copyText(text: String): String

/** Whether the app runs on a tablet (Android with a smallest width of 600 dp or more, or an iPad); false on desktop and web. */
expect fun isTabletDevice(): Boolean

/**
 * Whether the device has a share sheet the app can send a picture through: Android, iOS, and browsers that can
 * share files. Desktop (and browsers without sharing) only have the clipboard, so Send would just repeat Copy.
 */
expect fun canShareNatively(): Boolean

/** Small persistent key/value settings (SharedPreferences / java.util.prefs / NSUserDefaults). */
expect fun loadSetting(key: String): String?
/** Saves a setting; read it back with [loadSetting]. */
expect fun saveSetting(key: String, value: String)

/**
 * What the app asks of the operating system. [SystemPlatform] is the real one; tests pass a fake, so they
 * can check what would be shared or saved without opening a share sheet or touching real settings.
 */
interface PlatformServices {
    /** Whether there's a real share sheet; without one the Send button is left out (Copy does the same job). */
    val canShare: Boolean get() = true

    /** Opens the share sheet with [text]; returns a short status line. */
    fun shareText(text: String): String

    /** Shares [png] with [caption]; returns a status line. */
    fun shareImage(png: ByteArray, caption: String): String

    /** Puts [png] on the clipboard ([caption] as a text fallback where supported); returns a status line. */
    fun copyImage(png: ByteArray, caption: String): String

    /** Puts [text] on the clipboard; returns a status line. */
    fun copyText(text: String): String

    /** A saved setting, or null if it was never saved. */
    fun loadSetting(key: String): String?

    /** Saves a setting, kept across launches. */
    fun saveSetting(key: String, value: String)
}

/** The real platform: the share sheet, clipboard and settings store of the device the app runs on. */
object SystemPlatform : PlatformServices {
    override val canShare: Boolean by lazy { canShareNatively() }

    override fun shareText(text: String) = com.madsonnoir.tokipona.shareText(text)

    override fun shareImage(png: ByteArray, caption: String) = com.madsonnoir.tokipona.shareImage(png, caption)

    override fun copyImage(png: ByteArray, caption: String) = com.madsonnoir.tokipona.copyImage(png, caption)

    override fun copyText(text: String) = com.madsonnoir.tokipona.copyText(text)

    override fun loadSetting(key: String) = com.madsonnoir.tokipona.loadSetting(key)

    override fun saveSetting(key: String, value: String) = com.madsonnoir.tokipona.saveSetting(key, value)
}
