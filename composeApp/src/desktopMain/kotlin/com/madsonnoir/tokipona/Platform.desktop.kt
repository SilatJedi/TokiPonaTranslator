package com.madsonnoir.tokipona

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

// Desktop (JVM): "Send" saves the picture to Pictures and copies text to the clipboard (there is no share
// sheet); copying uses the AWT clipboard and settings are stored with java.util.prefs.

actual fun fontFamilyFromBytes(bytes: ByteArray): FontFamily =
    FontFamily(Font(identity = "sitelen-pona", data = bytes))

actual fun shareText(text: String): String {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    return "Copied to clipboard - paste it into your messaging app"
}

actual fun encodePng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray =
    org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap())
        .encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes

actual fun shareImage(png: ByteArray, caption: String): String {
    val directory = java.io.File(System.getProperty("user.home"), "Pictures").apply { mkdirs() }
    val file = java.io.File(directory, "sitelen-sitelen-${System.currentTimeMillis()}.png")
    file.writeBytes(png)
    copyImage(png, caption)
    return "Picture copied - paste it into Messages (also saved to ${file.absolutePath})"
}

/** Offers the picture as an image, with the sitelen pona caption as a plain-text fallback. */
private class ImageWithText(private val image: java.awt.Image, private val text: String) : java.awt.datatransfer.Transferable {
    /** What the clipboard offers for a copied picture: the image, and its text. */
    private val flavors = arrayOf(java.awt.datatransfer.DataFlavor.imageFlavor, java.awt.datatransfer.DataFlavor.stringFlavor)
    override fun getTransferDataFlavors() = flavors
    override fun isDataFlavorSupported(flavor: java.awt.datatransfer.DataFlavor) = flavor in flavors
    override fun getTransferData(flavor: java.awt.datatransfer.DataFlavor): Any = when (flavor) {
        java.awt.datatransfer.DataFlavor.imageFlavor -> image
        java.awt.datatransfer.DataFlavor.stringFlavor -> text
        else -> throw java.awt.datatransfer.UnsupportedFlavorException(flavor)
    }
}

actual fun copyImage(png: ByteArray, caption: String): String {
    val image = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(png)) ?: return "Couldn't read the picture"
    Toolkit.getDefaultToolkit().systemClipboard.setContents(ImageWithText(image, caption), null)
    return "Picture copied - paste it into Messages"
}

actual fun copyText(text: String): String {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    return "Copied"
}

/** The app's settings store (Java preferences). */
private val preferences by lazy { java.util.prefs.Preferences.userRoot().node("com/madsonnoir/tokipona") }
actual fun loadSetting(key: String): String? = runCatching { preferences.get(key, null) }.getOrNull()
actual fun saveSetting(key: String, value: String) { runCatching { preferences.put(key, value); preferences.flush() } }

actual fun isTabletDevice(): Boolean = false

actual fun canShareNatively(): Boolean = false
