package com.ricardofrango.firebook.settings

import web.storage.localStorage

/** [DeviceSettings] in the browser's local storage: kept after the tab is closed, shared by the app's tabs. */
class BrowserDeviceSettings : DeviceSettings {

    override fun read(key: String): String? = runCatching { localStorage.getItem(PREFIX + key) }.getOrNull()

    override fun write(key: String, value: String) {
        runCatching { localStorage.setItem(PREFIX + key, value) }
    }

    private companion object {
        const val PREFIX = "firebook."
    }
}
