package com.example.iranplatereader.app.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSettingsTest {
    @Test
    fun scheduledThemeCrossesMidnightAndUsesExclusiveEnd() {
        val settings = ThemeSettings(ThemeMode.SCHEDULED, darkStart = 22 * 60, lightStart = 6 * 60)
        assertFalse(settings.isDark(false, 21 * 60 + 59))
        assertTrue(settings.isDark(false, 22 * 60))
        assertTrue(settings.isDark(false, 0))
        assertTrue(settings.isDark(false, 6 * 60 - 1))
        assertFalse(settings.isDark(true, 6 * 60))
    }

    @Test
    fun scheduledThemeWorksWithinOneDay() {
        val settings = ThemeSettings(ThemeMode.SCHEDULED, darkStart = 8 * 60, lightStart = 17 * 60)
        assertFalse(settings.isDark(false, 7 * 60))
        assertTrue(settings.isDark(false, 8 * 60))
        assertFalse(settings.isDark(false, 17 * 60))
    }

    @Test
    fun settingsSurviveRepositoryRecreation() {
        val storage = MemoryStorage()
        val settings = ThemeSettings(ThemeMode.SCHEDULED, 1200, 420)
        assertTrue(ThemeSettingsRepository(storage).save(settings))
        assertEquals(settings, ThemeSettingsRepository(storage).load())
    }

    @Test(expected = IllegalArgumentException::class)
    fun scheduledThemeRequiresDifferentExplicitTimes() {
        ThemeSettings(ThemeMode.SCHEDULED, 600, 600)
    }

    @Test
    fun storageFailureIsReported() {
        val storage = object : ThemeSettingsStorage {
            override fun read(): Map<String, String> = emptyMap()
            override fun write(values: Map<String, String>): Boolean = false
        }
        assertFalse(ThemeSettingsRepository(storage).save(ThemeSettings(ThemeMode.DARK)))
    }

    private class MemoryStorage : ThemeSettingsStorage {
        private var values: Map<String, String> = emptyMap()
        override fun read() = values
        override fun write(values: Map<String, String>): Boolean {
            this.values = values.toMap()
            return true
        }
    }
}
