package com.example.iranplatereader.app.theme

import android.content.Context

class AndroidThemeSettingsStorage(context: Context) : ThemeSettingsStorage {
    private val preferences = context.applicationContext.getSharedPreferences("theme_settings", Context.MODE_PRIVATE)

    override fun read(): Map<String, String> = buildMap {
        // buildMap's receiver also has a keys property, which starts empty.
        for (key in Companion.keys) {
            preferences.getString(key, null)?.let { put(key, it) }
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
