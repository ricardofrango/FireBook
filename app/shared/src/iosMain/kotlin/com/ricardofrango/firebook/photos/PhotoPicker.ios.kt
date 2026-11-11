package com.ricardofrango.firebook.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.max

/** UIKit's image picker, for the camera (NSCameraUsageDescription in Info.plist) and the photo library. */
@Composable
actual fun rememberPhotoPicker(onPicked: (ByteArray?) -> Unit): PhotoPicker {
    val currentOnPicked by rememberUpdatedState(onPicked)
    // The picker holds its delegate weakly: remembered here so it lives while the screen does
    val delegate = remember { PickerDelegate { currentOnPicked(it) } }
    return remember {
        object : PhotoPicker {
            override val canTakePhoto = UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

            override fun takePhoto() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

            override fun choosePhoto() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary)

            private fun present(source: UIImagePickerControllerSourceType) {
                val picker = UIImagePickerController()
                picker.sourceType = source
                picker.delegate = delegate
                topViewController()?.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

private class PickerDelegate(private val onPicked: (ByteArray?) -> Unit) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        onPicked(image?.let(::scaledJpeg))
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
    }
}

/** [image] upright (drawing applies its orientation) and at most [PhotoPicker.MAX_SIDE] pixels, as a JPEG. */
@OptIn(ExperimentalForeignApi::class)
private fun scaledJpeg(image: UIImage): ByteArray? {
    val (width, height) = image.size.useContents { width to height }
    if (width <= 0 || height <= 0) return null
    val scale = minOf(1.0, PhotoPicker.MAX_SIDE / max(width, height))
    val format = UIGraphicsImageRendererFormat.defaultFormat().apply { this.scale = 1.0 }
    val renderer = UIGraphicsImageRenderer(size = CGSizeMake(width * scale, height * scale), format = format)
    val upright = renderer.imageWithActions { image.drawInRect(CGRectMake(0.0, 0.0, width * scale, height * scale)) }
    return UIImageJPEGRepresentation(upright, PhotoPicker.JPEG_QUALITY / 100.0)?.toByteArray()
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val bytes = ByteArray(length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}

private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
