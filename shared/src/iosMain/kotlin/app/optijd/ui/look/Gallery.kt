@file:OptIn(ExperimentalForeignApi::class)

package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import app.optijd.data.slow
import app.optijd.data.toBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val MOST = 4096.0 // dots wide or high

/** The photos of iOS, in a window of iOS itself: optijd only gets the one you choose, and needs no permission for it. */
private class Gallery(private val picked: (NSData?) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
    fun open() {
        var top: UIViewController = (UIApplication.sharedApplication.windows.firstOrNull { (it as? UIWindow)?.isKeyWindow() == true } as? UIWindow)?.rootViewController ?: return
        while (true) top = top.presentedViewController ?: break
        val wish = PHPickerConfiguration().apply { filter = PHPickerFilter.imagesFilter }
        val picker = PHPickerViewController(wish)
        picker.delegate = this
        top.presentViewController(picker, true, null)
    }

    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, null)
        val item = (didFinishPicking.firstOrNull() as? PHPickerResult)?.itemProvider ?: return
        item.loadDataRepresentationForTypeIdentifier("public.image") { data, _ -> dispatch_async(dispatch_get_main_queue()) { picked(data) } }
    }
}

/** iOS keeps photos in its own way (HEIC), and how you held the camera next to it: drawn once, upright, it is a plain photo. */
private fun plain(data: NSData): ByteArray? {
    val photo = UIImage.imageWithData(data) ?: return null
    val (w, h) = photo.size.useContents { width * photo.scale to height * photo.scale }
    if (w < 1 || h < 1) return null
    val k = minOf(1.0, MOST / maxOf(w, h))
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(w * k, h * k), true, 1.0)
    photo.drawInRect(CGRectMake(0.0, 0.0, w * k, h * k))
    val upright = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    return upright?.let { UIImageJPEGRepresentation(it, 0.95) }?.toBytes()
}

@Composable
internal actual fun rememberGallery(done: (ImageBitmap?) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val tell by rememberUpdatedState(done)
    val gallery = remember { // iOS does not hold on to it: this does
        Gallery { data -> scope.launch { tell(withContext(slow) { data?.let(::plain)?.let(::decode) }) } }
    }
    return gallery::open
}
