package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.presentation.theme.ThemeChoice
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import com.ricardofrango.firebook.settings.InMemoryDeviceSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeSettingsTest {

    @Test
    fun followsTheSystem_untilAChoiceIsMade() {
        assertEquals(ThemeChoice.SYSTEM, ThemeSettings(InMemoryDeviceSettings()).choice.value)
    }

    @Test
    fun theChoice_isKeptOnTheDevice() {
        val settings = InMemoryDeviceSettings()
        ThemeSettings(settings).choose(ThemeChoice.LIGHT)

        assertEquals(ThemeChoice.LIGHT, ThemeSettings(settings).choice.value)
    }

    @Test
    fun anUnknownStoredValue_followsTheSystem() {
        val settings = InMemoryDeviceSettings()
        settings.write("theme", "sepia")

        assertEquals(ThemeChoice.SYSTEM, ThemeSettings(settings).choice.value)
    }

    @Test
    fun darkOrLight_followsTheChoice_orTheSystem() {
        assertTrue(ThemeChoice.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeChoice.SYSTEM.isDark(systemDark = false))
        assertTrue(ThemeChoice.DARK.isDark(systemDark = false))
        assertFalse(ThemeChoice.LIGHT.isDark(systemDark = true))
    }
}
