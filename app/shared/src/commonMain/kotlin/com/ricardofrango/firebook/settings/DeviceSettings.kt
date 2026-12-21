package com.ricardofrango.firebook.settings

/**
 * Plain settings kept on this device across runs of the app, such as the theme chosen in "A minha conta". Not for
 * secrets: the session lives in [com.ricardofrango.firebook.auth.data.TokenStorage].
 *
 * Implemented per platform: shared preferences on Android, user defaults on iOS, the browser's local storage on the web.
 * Implementations return null instead of failing when a value cannot be read.
 */
interface DeviceSettings {
    fun read(key: String): String?
    fun write(key: String, value: String)
}
