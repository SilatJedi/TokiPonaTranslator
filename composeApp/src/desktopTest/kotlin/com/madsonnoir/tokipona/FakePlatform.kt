package com.madsonnoir.tokipona

import java.util.Collections

/** In-memory [PlatformServices]: records what would be shared or copied, and keeps settings in a map. */
class FakePlatform(
    settings: Map<String, String> = emptyMap(),
    /** When set, every share/copy throws this, as a failing share sheet or clipboard would. */
    private val failure: Throwable? = null,
    /** Whether the fake has a share sheet (phones, sharing browsers) or only a clipboard (desktop). */
    override val canShare: Boolean = true,
) : PlatformServices {
    enum class Kind { TEXT, IMAGE, COPIED_IMAGE, COPIED_TEXT }

    class Sent(val kind: Kind, val text: String, val png: ByteArray?)

    val settings: MutableMap<String, String> = Collections.synchronizedMap(settings.toMutableMap())
    val sent: MutableList<Sent> = Collections.synchronizedList(mutableListOf())

    override fun shareText(text: String) = record(Kind.TEXT, text, null, "Shared")

    override fun shareImage(png: ByteArray, caption: String) = record(Kind.IMAGE, caption, png, "Shared image")

    override fun copyImage(png: ByteArray, caption: String) = record(Kind.COPIED_IMAGE, caption, png, "Copied image")

    override fun copyText(text: String) = record(Kind.COPIED_TEXT, text, null, "Copied")

    override fun loadSetting(key: String): String? = settings[key]

    override fun saveSetting(key: String, value: String) {
        settings[key] = value
    }

    private fun record(kind: Kind, text: String, png: ByteArray?, status: String): String {
        failure?.let { throw it }
        sent += Sent(kind, text, png)
        return status
    }
}
