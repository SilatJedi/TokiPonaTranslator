package com.madsonnoir.tokipona

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font

// Browser build: clipboard and sharing go through the Web APIs, settings through localStorage.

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

actual fun loadSetting(key: String): String? = runCatching { jsGetItem(key) }.getOrNull()
actual fun saveSetting(key: String, value: String) { runCatching { jsSetItem(key, value) } }

// ------------------------------------------------------------------ JS interop

private fun toUint8Array(bytes: ByteArray): JsAny {
    val a = jsNewUint8Array(bytes.size)
    for (i in bytes.indices) jsSetByte(a, i, bytes[i].toInt() and 0xFF)
    return a
}

private fun jsNewUint8Array(size: Int): JsAny = js("new Uint8Array(size)")
private fun jsSetByte(a: JsAny, i: Int, v: Int): Unit = js("a[i] = v")
private fun jsCopyText(text: String): Unit = js("navigator.clipboard.writeText(text).catch(function (e) { console.log(e); })")
private fun jsCopyImage(bytes: JsAny): Unit = js(
    "navigator.clipboard.write([new ClipboardItem({ 'image/png': new Blob([bytes], { type: 'image/png' }) })])" +
        ".catch(function (e) { console.log(e); })"
)
private fun jsDownload(bytes: JsAny, name: String): Unit = js(
    "(function () { var url = URL.createObjectURL(new Blob([bytes], { type: 'image/png' }));" +
        " var a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a);" +
        " a.click(); a.remove(); setTimeout(function () { URL.revokeObjectURL(url); }, 10000); })()"
)
private fun jsShareImage(bytes: JsAny, name: String, text: String): Boolean = js(
    "(function () { try { var f = new File([bytes], name, { type: 'image/png' });" +
        " if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false;" +
        " navigator.share({ files: [f], text: text }).catch(function (e) { console.log(e); }); return true;" +
        " } catch (e) { return false; } })()"
)
private fun jsGetItem(key: String): String? = js("window.localStorage.getItem(key)")
private fun jsSetItem(key: String, value: String): Unit = js("window.localStorage.setItem(key, value)")
