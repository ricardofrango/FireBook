@file:OptIn(ExperimentalWasmJsInterop::class)

package com.ricardofrango.firebook.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import js.array.jsArrayOf
import js.typedarrays.toUint8Array
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.time.Duration.Companion.minutes
import web.blob.Blob
import web.blob.BlobPropertyBag
import web.timers.setTimeout
import web.url.URL
import web.window.WindowProxy
import web.window.WindowTarget
import web.window.window
import web.window.`_blank`

/**
 * Shows the PDF in a new tab through a blob URL. Browsers only let a click open a tab, and the bytes come later, so
 * [prepare] opens an empty tab in the click and [open] points it at the PDF; without [prepare] the tab is opened
 * straight from [open], which a popup blocker may refuse.
 */
@Composable
actual fun rememberPdfOpener(): PdfOpener = remember {
    object : PdfOpener {
        private var reserved: WindowProxy? = null

        override fun prepare() {
            reserved?.close()
            reserved = window.open(target = WindowTarget._blank)
        }

        override fun cancel() {
            reserved?.close()
            reserved = null
        }

        override suspend fun open(fileName: String, bytes: ByteArray): Boolean {
            val blob = Blob(jsArrayOf<JsAny>(bytes.toUint8Array()), pdfOptions())
            val url = URL.createObjectURL(blob)
            val tab = reserved
            reserved = null
            val shown = if (tab != null && !tab.closed) {
                tab.location.href = url
                true
            } else {
                window.open(url, WindowTarget._blank) != null
            }
            // The tab has read the URL by then
            setTimeout(1.minutes) { URL.revokeObjectURL(url) }
            return shown
        }
    }
}

private fun pdfOptions(): BlobPropertyBag = js("({ type: 'application/pdf' })")
