package com.ricardofrango.firebook.reports

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Writes the PDF to `cacheDir/reports/` and opens it with the viewer the person has, through the app's FileProvider
 * (`<package>.photos`, declared in the Android app's manifest; its paths include `reports/`); the share sheet if there is no viewer.
 */
@Composable
actual fun rememberPdfOpener(): PdfOpener {
    val context = LocalContext.current
    return remember(context) {
        object : PdfOpener {
            override fun open(fileName: String, bytes: ByteArray) {
                val file = File(context.cacheDir, "reports/${File(fileName).name}").apply { parentFile?.mkdirs() }
                file.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).newTask(context)
                try {
                    context.startActivity(view)
                } catch (e: ActivityNotFoundException) {
                    val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send, null).newTask(context))
                }
            }
        }
    }
}

private fun Intent.newTask(context: Context): Intent = apply { if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
