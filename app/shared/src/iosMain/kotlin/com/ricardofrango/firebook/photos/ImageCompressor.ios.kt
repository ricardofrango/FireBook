@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.ricardofrango.firebook.photos

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.refTo
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy

actual fun createImageCompressor(): ImageCompressor = IosImageCompressor

/**
 * Redraws the photo upright and no larger than [PhotoCompression.MAX_EDGE_PX] on its longer side, then encodes it as
 * JPEG at the highest quality that fits. Redrawing also applies the camera's orientation, which the JPEG encoder
 * would otherwise drop.
 */
private object IosImageCompressor : ImageCompressor {
    override suspend fun compress(image: ByteArray, maxBytes: Int): ByteArray? {
        val original = UIImage.imageWithData(image.toNSData()) ?: return null
        val upright = original.redrawnToLongEdge(PhotoCompression.MAX_EDGE_PX) ?: return null
        return fitQuality(maxBytes, PhotoCompression.QUALITIES) { quality ->
            UIImageJPEGRepresentation(upright, quality / 100.0)?.toByteArray()
        }
    }

    /** Draws the photo at one pixel per point into a new image, scaled down when its longer side is over [maxEdge]. */
    private fun UIImage.redrawnToLongEdge(maxEdge: Int): UIImage? {
        val pixelWidth = size.useContents { width } * scale
        val pixelHeight = size.useContents { height } * scale
        val longEdge = maxOf(pixelWidth, pixelHeight)
        if (longEdge <= 0.0) return null
        val factor = minOf(1.0, maxEdge / longEdge)
        val width = pixelWidth * factor
        val height = pixelHeight * factor
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), false, 1.0)
        try {
            drawInRect(CGRectMake(0.0, 0.0, width, height))
            return UIGraphicsGetImageFromCurrentImageContext()
        } finally {
            UIGraphicsEndImageContext()
        }
    }
}

private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
}

private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { out ->
    if (out.isNotEmpty()) memcpy(out.refTo(0), bytes, length)
}
