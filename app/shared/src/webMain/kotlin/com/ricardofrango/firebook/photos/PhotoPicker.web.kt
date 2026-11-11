package com.ricardofrango.firebook.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import web.blob.arrayBuffer
import js.typedarrays.Int8Array
import js.typedarrays.toByteArray
import kotlinx.coroutines.launch
import web.dom.document
import web.events.EventHandler
import web.html.HTMLInputElement
import web.html.InputType
import web.html.file

/** A file chooser for JPEG, PNG, and WebP images; the file is sent as it is (the server checks it again). */
@Composable
actual fun rememberPhotoPicker(onPicked: (ByteArray?) -> Unit): PhotoPicker {
    val currentOnPicked by rememberUpdatedState(onPicked)
    val scope = rememberCoroutineScope()
    return remember {
        object : PhotoPicker {
            override val canTakePhoto = false

            override fun takePhoto() = choosePhoto()

            override fun choosePhoto() {
                val input = document.createElement("input") as HTMLInputElement
                input.type = InputType.file
                input.accept = "image/jpeg,image/png,image/webp"
                input.onchange = EventHandler {
                    val file = input.files?.item(0) ?: return@EventHandler
                    scope.launch { currentOnPicked(runCatching { Int8Array(file.arrayBuffer()).toByteArray() }.getOrNull()) }
                }
                input.click()
            }
        }
    }
}
