package com.ricardofrango.firebook.settings

import platform.Foundation.NSUserDefaults

/** [DeviceSettings] in the app's standard user defaults. */
class UserDefaultsDeviceSettings : DeviceSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(key: String): String? = runCatching { defaults.stringForKey(PREFIX + key) }.getOrNull()

    override fun write(key: String, value: String) {
        runCatching { defaults.setObject(value, forKey = PREFIX + key) }
    }

    private companion object {
        const val PREFIX = "firebook."
    }
}
