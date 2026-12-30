package com.example.iranplatereader.app.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Only the isolated Robolectric preference store, never a device's operator settings. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AndroidThemeSettingsStorageTest {
    @Test
    fun wrongPreferenceTypeDoesNotCrashOrModifyStoredValues() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = AndroidThemeSettingsStorage(context)
        val preferences = context.getSharedPreferences("theme_settings", Context.MODE_PRIVATE)
        val sentinel = "synthetic-unknown-key"
        assertTrue(storage.write(emptyMap()))
        try {
            assertTrue(preferences.edit().putString("mode", "SCHEDULED")
                .putInt("darkStart", 1200)
                .putString("lightStart", "420")
                .putString(sentinel, "retained").commit())
            val before = preferences.all.toMap()
            val repository = ThemeSettingsRepository(storage)
            assertEquals(ThemeSettings(ThemeMode.SYSTEM, lightStart = 420), repository.load())
            assertEquals(before, preferences.all)
            // An explicit user save can repair known values without touching unknown keys.
            assertTrue(repository.save(ThemeSettings(ThemeMode.DARK, lightStart = 420)))
            assertEquals(ThemeSettings(ThemeMode.DARK, lightStart = 420), repository.load())
            assertEquals("retained", preferences.getString(sentinel, null))
        } finally {
            assertTrue(storage.write(emptyMap()))
            assertTrue(preferences.edit().remove(sentinel).commit())
        }
    }
}
