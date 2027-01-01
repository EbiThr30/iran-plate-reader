package com.example.iranplatereader.app.theme

import java.util.concurrent.CancellationException

enum class ThemeMode { SYSTEM, LIGHT, DARK, SCHEDULED }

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
                if (start < end) minuteOfDay in start until end
                else minuteOfDay >= start || minuteOfDay < end
            }
        }
    }
}

interface ThemeSettingsStorage {
    fun read(): Map<String, String>
    fun write(values: Map<String, String>): Boolean
}

class ThemeSettingsRepository(private val storage: ThemeSettingsStorage) {
    fun load(): ThemeSettings {
        val values = try {
            storage.read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // An unavailable preference store must not crash the first composition.
            return ThemeSettings()
        }
        // Stored values can outlive a version or be partially written by older
        // builds. Treat malformed preferences as unavailable rather than crash
        // the first composition. Keep valid values; never rewrite on read.
        val requestedMode = ThemeMode.entries.firstOrNull { it.name == values["mode"] } ?: ThemeMode.SYSTEM
        val darkStart = values["darkStart"]?.toIntOrNull()?.takeIf { it in 0 until 1440 }
        val lightStart = values["lightStart"]?.toIntOrNull()?.takeIf { it in 0 until 1440 }
        val mode = if (requestedMode == ThemeMode.SCHEDULED &&
            (darkStart == null || lightStart == null || darkStart == lightStart)) ThemeMode.SYSTEM
            else requestedMode
        return ThemeSettings(mode, darkStart, lightStart)
    }

    fun save(settings: ThemeSettings): Boolean {
        val values = buildMap {
            put("mode", settings.mode.name)
            settings.darkStart?.let { put("darkStart", it.toString()) }
            settings.lightStart?.let { put("lightStart", it.toString()) }
        }
        return try {
            storage.write(values)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }
}
