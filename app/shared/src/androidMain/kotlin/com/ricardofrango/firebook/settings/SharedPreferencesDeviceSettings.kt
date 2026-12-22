package com.ricardofrango.firebook.settings

import android.content.Context

/** [DeviceSettings] in the app's own shared preferences file. */
class SharedPreferencesDeviceSettings(context: Context) : DeviceSettings {
    private val preferences = context.applicationContext.getSharedPreferences("firebook.settings", Context.MODE_PRIVATE)

    // A value of another type under the key (ClassCastException) reads as none
    override fun read(key: String): String? = runCatching { preferences.getString(key, null) }.getOrNull()

    override fun write(key: String, value: String) {
        runCatching { preferences.edit().putString(key, value).apply() }
    }
}
