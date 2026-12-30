package com.example.iranplatereader.app.theme

import android.content.Context

class AndroidThemeSettingsStorage(context: Context) : ThemeSettingsStorage {
    private val preferences = context.applicationContext.getSharedPreferences("theme_settings", Context.MODE_PRIVATE)

    override fun read(): Map<String, String> = buildMap {
        // A legacy or damaged value may have the wrong SharedPreferences type.
        // Take a single snapshot, inspect only this store's known keys, and
        // leave all values intact until the user expressly saves a setting.
        val snapshot = preferences.all
        for (key in Companion.keys) {
            (snapshot[key] as? String)?.let { put(key, it) }
        }
    }

    override fun write(values: Map<String, String>): Boolean {
        val editor = preferences.edit()
        for (key in keys) {
            val value = values[key]
            if (value == null) editor.remove(key) else editor.putString(key, value)
        }
        return editor.commit()
    }

    private companion object {
        val keys = listOf("mode", "darkStart", "lightStart")
    }
}
