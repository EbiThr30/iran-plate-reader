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
    fun unknownThemeAndMalformedTimeFallBackWithoutOverwritingStoredValues() {
        val original = mapOf("mode" to "removed-mode", "darkStart" to "bad", "lightStart" to "420")
        val storage = MemoryStorage()
        storage.write(original)
        assertEquals(ThemeSettings(ThemeMode.SYSTEM, lightStart = 420), ThemeSettingsRepository(storage).load())
        assertEquals(original, storage.read())
    }

    @Test
    fun incompleteOutOfRangeOrEqualScheduleUsesSystemButRetainsValidTimes() {
        val storage = MemoryStorage()
        val repository = ThemeSettingsRepository(storage)
        val invalid = listOf(
            mapOf("mode" to "SCHEDULED", "darkStart" to "-1", "lightStart" to "420") to
                ThemeSettings(ThemeMode.SYSTEM, lightStart = 420),
            mapOf("mode" to "SCHEDULED", "darkStart" to "1200", "lightStart" to "1440") to
                ThemeSettings(ThemeMode.SYSTEM, darkStart = 1200),
            mapOf("mode" to "SCHEDULED", "darkStart" to "600", "lightStart" to "600") to
                ThemeSettings(ThemeMode.SYSTEM, darkStart = 600, lightStart = 600),
            mapOf("mode" to "SCHEDULED") to ThemeSettings(),
        )
        invalid.forEach { (original, safe) ->
            storage.write(original)
            assertEquals(safe, repository.load())
            assertEquals(original, storage.read())
        }
    }

    @Test
    fun validExplicitModeSurvivesInvalidOptionalScheduleValue() {
        val storage = MemoryStorage()
        storage.write(mapOf("mode" to "DARK", "darkStart" to "1440", "lightStart" to "420"))
        assertEquals(ThemeSettings(ThemeMode.DARK, lightStart = 420), ThemeSettingsRepository(storage).load())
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
