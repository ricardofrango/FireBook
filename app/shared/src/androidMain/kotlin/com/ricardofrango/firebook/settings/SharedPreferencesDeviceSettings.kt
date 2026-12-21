package com.ricardofrango.firebook.settings

import android.content.Context

/** [DeviceSettings] in the app's own shared preferences file. */
class SharedPreferencesDeviceSettings(context: Context) : DeviceSettings {
    private val preferences = context.applicationContext.getSharedPreferences("firebook.settings", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
}
