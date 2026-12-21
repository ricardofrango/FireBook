package com.ricardofrango.firebook.presentation.theme

import com.ricardofrango.firebook.settings.DeviceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** "Aparência" in "A minha conta": follow the system ("Sistema"), or always light ("Claro") or dark ("Escuro"). */
enum class ThemeChoice(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    /** Whether the app is dark with this choice, when the system is dark or not ([systemDark]). */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /** The choice stored as [id]; [SYSTEM] when none or unknown. */
        fun fromId(id: String?): ThemeChoice = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * The theme chosen on this device, read by the app's root ([com.ricardofrango.firebook.App]) so a choice applies at once
 * on every screen, and kept in [settings] for the next runs. One per app.
 */
class ThemeSettings(private val settings: DeviceSettings) {
    private val _choice = MutableStateFlow(ThemeChoice.fromId(settings.read(KEY)))
    val choice: StateFlow<ThemeChoice> = _choice.asStateFlow()

    fun choose(choice: ThemeChoice) {
        settings.write(KEY, choice.id)
        _choice.value = choice
    }

    private companion object {
        const val KEY = "theme"
    }
}
