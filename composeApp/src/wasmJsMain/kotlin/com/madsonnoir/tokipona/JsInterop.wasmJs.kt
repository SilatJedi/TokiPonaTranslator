// Kotlin/Wasm's JavaScript interop (js(...), JsAny) is still experimental, so this file opts in. The IDE can't
// see inside js("...") strings: it reports their parameters as unused and thinks getItem never returns null
// (it returns null for a missing key), hence the file-level suppressions. Keep only JS bridges in this file.
@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UNUSED_PARAMETER", "unused", "RedundantNullableReturnType")

package com.madsonnoir.tokipona

internal fun toUint8Array(bytes: ByteArray): JsAny {
    val a = jsNewUint8Array(bytes.size)
    for (i in bytes.indices) jsSetByte(a, i, bytes[i].toInt() and 0xFF)
    return a
}

internal fun jsNewUint8Array(size: Int): JsAny = js("new Uint8Array(size)")
internal fun jsSetByte(a: JsAny, i: Int, v: Int): Unit = js("a[i] = v")
internal fun jsCopyText(text: String): Unit = js("navigator.clipboard.writeText(text).catch(function (e) { console.log(e); })")
internal fun jsCopyImage(bytes: JsAny): Unit = js(
    "navigator.clipboard.write([new ClipboardItem({ 'image/png': new Blob([bytes], { type: 'image/png' }) })])" +
        ".catch(function (e) { console.log(e); })"
)
internal fun jsDownload(bytes: JsAny, name: String): Unit = js(
    "(function () { var url = URL.createObjectURL(new Blob([bytes], { type: 'image/png' }));" +
        " var a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a);" +
        " a.click(); a.remove(); setTimeout(function () { URL.revokeObjectURL(url); }, 10000); })()"
)
internal fun jsShareImage(bytes: JsAny, name: String, text: String): Boolean = js(
    "(function () { try { var f = new File([bytes], name, { type: 'image/png' });" +
        " if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false;" +
        " navigator.share({ files: [f], text: text }).catch(function (e) { console.log(e); }); return true;" +
        " } catch (e) { return false; } })()"
)
internal fun jsGetItem(key: String): String? = js("window.localStorage.getItem(key)")
internal fun jsSetItem(key: String, value: String): Unit = js("window.localStorage.setItem(key, value)")
