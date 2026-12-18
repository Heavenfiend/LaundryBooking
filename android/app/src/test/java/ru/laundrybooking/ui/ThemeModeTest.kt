package ru.laundrybooking.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun preferenceValuesRemainCompatibleWithPreviousApp() {
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.fromPreference(mode.name))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromPreference(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromPreference("unknown"))
    }

    @Test
    fun manualThemeOverridesSystemThemeInEitherDirection() {
        assertTrue(ThemeMode.DARK.usesDarkColors(systemIsDark = false))
        assertFalse(ThemeMode.LIGHT.usesDarkColors(systemIsDark = true))
        assertTrue(ThemeMode.SYSTEM.usesDarkColors(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.usesDarkColors(systemIsDark = false))
    }
}
