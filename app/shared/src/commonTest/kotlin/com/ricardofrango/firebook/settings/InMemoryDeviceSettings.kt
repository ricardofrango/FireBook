package com.ricardofrango.firebook.settings

/** Device settings kept in memory: what a later run of the app would read back from the same storage. */
class InMemoryDeviceSettings : DeviceSettings {
    private val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String) {
        values[key] = value
    }
}
