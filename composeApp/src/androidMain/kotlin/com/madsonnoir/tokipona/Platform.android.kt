package com.madsonnoir.tokipona

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.edit
import java.io.File

// Android: sharing opens the system share sheet, pictures go through the FileProvider declared in
// :androidApp's manifest, and settings are stored in SharedPreferences. [initAndroidPlatform] must run first.

/** The application context, set by [initAndroidPlatform]; used for the share sheet, clipboard, files and settings. */
@SuppressLint("StaticFieldLeak")
internal lateinit var appContext: Context

/** Called once by the Android app (`:androidApp`'s MainActivity) before showing [App]. */
fun initAndroidPlatform(context: Context) {
    appContext = context.applicationContext
}

actual fun fontFamilyFromBytes(bytes: ByteArray): FontFamily {
    val file = File(appContext.cacheDir, "sitelen_pona.otf")
    if (!file.exists() || file.length() != bytes.size.toLong()) file.writeBytes(bytes)
    return FontFamily(Font(file))
}

actual fun shareText(text: String): String {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "Send toki pona").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    appContext.startActivity(chooser)
    return ""
}

actual fun encodePng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
}

actual fun shareImage(png: ByteArray, caption: String): String {
    val directory = File(appContext.cacheDir, "shared").apply { mkdirs() }
    val file = File(directory, "sitelen-sitelen.png").apply { writeBytes(png) }
    val uri = androidx.core.content.FileProvider.getUriForFile(appContext, "${appContext.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, "Send sitelen sitelen")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    appContext.startActivity(chooser)
    return ""
}

actual fun copyImage(png: ByteArray, caption: String): String {
    val directory = File(appContext.cacheDir, "shared").apply { mkdirs() }
    val file = File(directory, "sitelen-sitelen-copy.png").apply { writeBytes(png) }
    val uri = androidx.core.content.FileProvider.getUriForFile(appContext, "${appContext.packageName}.files", file)
    val clip = android.content.ClipData.newUri(appContext.contentResolver, "sitelen sitelen", uri)
    clip.addItem(android.content.ClipData.Item(caption))
    val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(clip)
    return "Picture copied (some apps only accept pictures through Send)"
}

actual fun copyText(text: String): String {
    val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("toki pona", text))
    return "Copied"
}

/** The app's settings store. */
private val preferences get() = appContext.getSharedPreferences("tokipona", Context.MODE_PRIVATE)
actual fun loadSetting(key: String): String? = runCatching { preferences.getString(key, null) }.getOrNull()
actual fun saveSetting(key: String, value: String) { runCatching { preferences.edit { putString(key, value) } } }

actual fun isTabletDevice(): Boolean =
    runCatching { appContext.resources.configuration.smallestScreenWidthDp >= 600 }.getOrDefault(false)

actual fun canShareNatively(): Boolean = true
