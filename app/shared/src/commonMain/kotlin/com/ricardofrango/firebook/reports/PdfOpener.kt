package com.ricardofrango.firebook.reports

import androidx.compose.runtime.Composable

/**
 * Shows a PDF with what the platform has: a PDF viewer on Android, Quick Look on iOS, a new tab on the web.
 *
 * Pairing contract (the web needs it, the others ignore it): call [prepare] synchronously in the click that asks for
 * the PDF, before anything is awaited, and then exactly one of [open] (the bytes arrived) or [cancel] (they did not,
 * or the screen went away). A [prepare] never followed by one of those leaves a blank tab behind; a second [prepare]
 * closes the tab the first one reserved.
 */
interface PdfOpener {
    /** Opens [bytes] as a PDF named [fileName]. Returns false when it could not be shown, so the screen can say so. */
    suspend fun open(fileName: String, bytes: ByteArray): Boolean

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
