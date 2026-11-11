package com.ricardofrango.firebook.photos

import androidx.compose.runtime.Composable

/**
 * Gets a photo from the device. Phones give it as a JPEG of at most [MAX_SIDE] pixels, with the camera's rotation
 * applied, so uploads stay small and HEIC photos are converted; the web sends the chosen file as it is.
 */
interface PhotoPicker {
    /** Whether [takePhoto] can be offered: a phone with a camera. Otherwise there is only [choosePhoto]. */
    val canTakePhoto: Boolean

    fun takePhoto()

    /** The gallery on phones, a file on the web and desktop. */
    fun choosePhoto()

    companion object {
        const val MAX_SIDE = 2048
        const val JPEG_QUALITY = 85
    }
}

/**
 * A [PhotoPicker] calling [onPicked] with the photo's bytes, or null when it could not be read. Nothing is called
 * when the person cancels.
 */
@Composable
expect fun rememberPhotoPicker(onPicked: (ByteArray?) -> Unit): PhotoPicker
