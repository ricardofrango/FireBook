package com.ricardofrango.firebook.reports

import androidx.compose.runtime.Composable

/** Shows a PDF with what the platform has: a PDF viewer on Android, Quick Look on iOS, a new tab on the web. */
interface PdfOpener {
    /** Opens [bytes] as a PDF named [fileName]. Safe to call from the click that asked for it. */
    fun open(fileName: String, bytes: ByteArray)

    /**
     * Called as soon as a PDF is asked for, before its bytes are loaded, so that a platform which only allows opening
     * a window straight from a click (the web) can reserve it. [open] then fills it; [cancel] closes it if the
     * bytes could not be loaded. Nothing to do on the other platforms.
     */
    fun prepare() {}

    fun cancel() {}
}

@Composable
expect fun rememberPdfOpener(): PdfOpener
