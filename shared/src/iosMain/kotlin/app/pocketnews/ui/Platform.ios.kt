package app.pocketnews.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIScreen
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

actual fun decodeImage(bytes: ByteArray, maxPx: Int): ImageBitmap? {
    val img = Image.makeFromEncoded(bytes)
    val w = img.width
    val h = img.height
    if (w <= 0 || h <= 0 || w.toLong() * h > 100_000_000L) return null
    if (w <= maxPx * 2) return img.toComposeImageBitmap()
    // scale down to about maxPx wide
    val nw = maxPx
    val nh = (h.toLong() * maxPx / w).toInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(nw, nh)
    surface.canvas.drawImageRect(img, Rect.makeWH(nw.toFloat(), nh.toFloat()))
    return surface.makeImageSnapshot().toComposeImageBitmap()
}

private fun topController(): UIViewController? {
    @Suppress("DEPRECATION")
    var vc = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (vc?.presentedViewController != null) vc = vc.presentedViewController
    return vc
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberShare(): (String, String) -> Unit = { _, text ->
    topController()?.let { top ->
        val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        // iPad: the sheet is a popover and needs an anchor
        sheet.popoverPresentationController?.sourceView = top.view
        sheet.popoverPresentationController?.sourceRect = top.view.bounds
        top.presentViewController(sheet, animated = true, completion = null)
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun screenWidthDp(): Float = UIScreen.mainScreen.bounds.useContents { size.width }.toFloat()
