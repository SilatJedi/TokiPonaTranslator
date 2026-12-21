package com.madsonnoir.tokipona

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIPasteboard

// iOS: sharing opens UIActivityViewController, copying uses UIPasteboard, and settings are stored in
// NSUserDefaults.

actual fun fontFamilyFromBytes(bytes: ByteArray): FontFamily =
    FontFamily(Font(identity = "sitelen-pona", data = bytes))

/** Shows the iOS share sheet for [items]. */
private fun present(items: List<Any>) {
    val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
    UIApplication.sharedApplication.keyWindow?.rootViewController
        ?.presentViewController(sheet, animated = true, completion = null)
}

actual fun shareText(text: String): String {
    present(listOf(text))
    return ""
}

actual fun encodePng(image: ImageBitmap): ByteArray =
    Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

/** Copies the bytes into an NSData. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned {
    NSData.create(bytes = it.addressOf(0), length = size.toULong())
}

actual fun shareImage(png: ByteArray, caption: String): String {
    val image = UIImage.imageWithData(png.toNSData()) ?: return "Couldn't create image"
    present(listOf(image, caption))
    return ""
}

actual fun copyImage(png: ByteArray, caption: String): String {
    val image = UIImage.imageWithData(png.toNSData()) ?: return "Couldn't create image"
    UIPasteboard.generalPasteboard.image = image
    return "Picture copied - paste it into Messages"
}

actual fun copyText(text: String): String {
    UIPasteboard.generalPasteboard.string = text
    return "Copied"
}

actual fun loadSetting(key: String): String? = platform.Foundation.NSUserDefaults.standardUserDefaults.stringForKey(key)
actual fun saveSetting(key: String, value: String) { platform.Foundation.NSUserDefaults.standardUserDefaults.setObject(value, key) }

actual fun isTabletDevice(): Boolean =
    platform.UIKit.UIDevice.currentDevice.userInterfaceIdiom == platform.UIKit.UIUserInterfaceIdiomPad

actual fun canShareNatively(): Boolean = true
