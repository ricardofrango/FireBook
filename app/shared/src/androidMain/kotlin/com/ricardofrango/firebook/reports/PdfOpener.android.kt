package com.ricardofrango.firebook.reports

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes the PDF to `cacheDir/reports/` and opens it with the viewer the person has, through the app's FileProvider
 * (`<package>.photos`, declared in the Android app's manifest; its paths include `reports/`); the share sheet if there is no viewer.
 */
@Composable
actual fun rememberPdfOpener(): PdfOpener {
    val context = LocalContext.current
    return remember(context) {
        object : PdfOpener {
            override suspend fun open(fileName: String, bytes: ByteArray): Boolean {
                val name = File(fileName).name.takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "report.pdf"
                val file = File(context.cacheDir, "reports/$name")
                try {
                    withContext(Dispatchers.IO) {
                        file.parentFile?.mkdirs()
                        file.writeBytes(bytes)
                    }
                } catch (e: IOException) {
                    return false
                }
                return try {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                    show(context, uri)
                } catch (e: IllegalArgumentException) {
                    // The file is outside what the FileProvider shares
                    false
                } catch (e: SecurityException) {
                    false
                }
            }
        }
    }
}

private fun show(context: Context, uri: Uri): Boolean {
    val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).newTask(context)
    return try {
        context.startActivity(view)
        true
    } catch (e: ActivityNotFoundException) {
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(send, null).newTask(context))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

private fun Intent.newTask(context: Context): Intent = apply { if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
