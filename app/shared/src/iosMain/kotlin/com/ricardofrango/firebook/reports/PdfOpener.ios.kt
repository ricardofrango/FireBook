package com.ricardofrango.firebook.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.QuickLook.QLPreviewController
import platform.QuickLook.QLPreviewControllerDataSourceProtocol
import platform.QuickLook.QLPreviewItemProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.darwin.NSInteger
import platform.darwin.NSObject

/** Writes the PDF to the temporary directory and shows it with Quick Look, which can also share and print it. */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberPdfOpener(): PdfOpener = remember {
    object : PdfOpener {
        override fun open(fileName: String, bytes: ByteArray) {
            val directory = NSURL.fileURLWithPath(NSTemporaryDirectory()).URLByAppendingPathComponent("reports", isDirectory = true) ?: return
            NSFileManager.defaultManager.createDirectoryAtURL(directory, withIntermediateDirectories = true, attributes = null, error = null)
            val url = directory.URLByAppendingPathComponent(NSURL.fileURLWithPath(fileName).lastPathComponent ?: "report.pdf") ?: return
            if (!bytes.toNSData().writeToURL(url, atomically = true)) return
            val controller = QLPreviewController()
            // The controller holds its data source weakly: the delegate is kept by the controller's own reference below
            val source = SingleFile(url)
            controller.dataSource = source
            sources += source
            (topViewController() ?: return).presentViewController(controller, animated = true, completion = null)
        }
    }
}

// Keeps the data source of the controller on screen alive; one report is open at a time, so this stays tiny
private val sources = mutableListOf<SingleFile>()

private class SingleFile(url: NSURL) : NSObject(), QLPreviewControllerDataSourceProtocol {
    private val item = PdfItem(url)

    override fun numberOfPreviewItemsInPreviewController(controller: QLPreviewController): NSInteger = 1

    override fun previewController(controller: QLPreviewController, previewItemAtIndex: NSInteger): QLPreviewItemProtocol = item
}

private class PdfItem(private val url: NSURL) : NSObject(), QLPreviewItemProtocol {
    override fun previewItemURL(): NSURL = url
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
