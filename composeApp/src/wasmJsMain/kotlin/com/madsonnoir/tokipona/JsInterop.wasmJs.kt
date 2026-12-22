// Kotlin/Wasm's JavaScript interop (js(...), JsAny) is still experimental, so this file opts in. The IDE can't
// see inside js("...") strings: it reports their parameters as unused and thinks getItem never returns null
// (it returns null for a missing key), hence the file-level suppressions. Keep only JS bridges in this file.
@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UNUSED_PARAMETER", "unused", "RedundantNullableReturnType")

package com.madsonnoir.tokipona

/** Copies [bytes] into a JavaScript Uint8Array, for the Web APIs below. */
internal fun toUint8Array(bytes: ByteArray): JsAny {
    val array = jsNewUint8Array(bytes.size)
    for (i in bytes.indices) jsSetByte(array, i, bytes[i].toInt() and 0xFF)
    return array
}

/** A new, zero-filled Uint8Array of [size] bytes. */
internal fun jsNewUint8Array(size: Int): JsAny = js("new Uint8Array(size)")
/** Sets byte [i] of Uint8Array [array] to [value]. */
internal fun jsSetByte(array: JsAny, i: Int, value: Int): Unit = js("array[i] = value")
/** Puts [text] on the clipboard (errors are logged to the browser console). */
internal fun jsCopyText(text: String): Unit = js("navigator.clipboard.writeText(text).catch(function (e) { console.log(e); })")
/** Puts PNG [bytes] on the clipboard as an image. */
internal fun jsCopyImage(bytes: JsAny): Unit = js(
    "navigator.clipboard.write([new ClipboardItem({ 'image/png': new Blob([bytes], { type: 'image/png' }) })])" +
        ".catch(function (e) { console.log(e); })"
)
/** Downloads PNG [bytes] as a file called [name]. */
internal fun jsDownload(bytes: JsAny, name: String): Unit = js(
    "(function () { var url = URL.createObjectURL(new Blob([bytes], { type: 'image/png' }));" +
        " var a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a);" +
        " a.click(); a.remove(); setTimeout(function () { URL.revokeObjectURL(url); }, 10000); })()"
)
/** Opens the browser's share sheet with the PNG and [text]; false if the browser can't share files. */
internal fun jsShareImage(bytes: JsAny, name: String, text: String): Boolean = js(
    "(function () { try { var f = new File([bytes], name, { type: 'image/png' });" +
        " if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false;" +
        " navigator.share({ files: [f], text: text }).catch(function (e) { console.log(e); }); return true;" +
        " } catch (e) { return false; } })()"
)
/** Whether the browser can share a PNG file through its share sheet (mostly mobile browsers). */
internal fun jsCanShareFiles(): Boolean = js(
    "(function () { try { var f = new File([new Uint8Array(1)], 'a.png', { type: 'image/png' });" +
        " return !!(navigator.canShare && navigator.canShare({ files: [f] })); } catch (e) { return false; } })()"
)
/** A value from localStorage, or null if missing. */
internal fun jsGetItem(key: String): String? = js("window.localStorage.getItem(key)")
/** Saves a value to localStorage. */
internal fun jsSetItem(key: String, value: String): Unit = js("window.localStorage.setItem(key, value)")
