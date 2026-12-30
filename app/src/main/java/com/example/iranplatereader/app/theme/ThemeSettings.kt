package com.example.iranplatereader.app.theme

enum class ThemeMode { SYSTEM, LIGHT, DARK, SCHEDULED }

/** UI-only theme preference; schedule values are local minutes after midnight (0–1439). */
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val darkStart: Int? = null,
    val lightStart: Int? = null,
) {
    init {
        require(darkStart == null || darkStart in 0 until 1440)
        require(lightStart == null || lightStart in 0 until 1440)
        require(mode != ThemeMode.SCHEDULED || (darkStart != null && lightStart != null && darkStart != lightStart))
    }

    fun isDark(systemDark: Boolean, minuteOfDay: Int): Boolean {
        require(minuteOfDay in 0 until 1440)
        return when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SCHEDULED -> {
                val start = requireNotNull(darkStart)
                val end = requireNotNull(lightStart)
                // The end minute is exclusive, including schedules that cross midnight.
                if (start < end) minuteOfDay in start until end
                else minuteOfDay >= start || minuteOfDay < end
            }
        }
    }
}

/** Persistence boundary for theme values; read does not write and write reports success. */
interface ThemeSettingsStorage {
    fun read(): Map<String, String>
    fun write(values: Map<String, String>): Boolean
}

class ThemeSettingsRepository(private val storage: ThemeSettingsStorage) {
    fun load(): ThemeSettings {
        val values = storage.read()
        val mode = values["mode"]?.let(ThemeMode::valueOf) ?: ThemeMode.SYSTEM
        val darkStart = values["darkStart"]?.toInt()
        val lightStart = values["lightStart"]?.toInt()
        return ThemeSettings(mode, darkStart, lightStart)
    }

    fun save(settings: ThemeSettings): Boolean = storage.write(
        buildMap {
            put("mode", settings.mode.name)
            settings.darkStart?.let { put("darkStart", it.toString()) }
            settings.lightStart?.let { put("lightStart", it.toString()) }
        },
    )
}
