package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri

/** Legacy checkpoints without a recognition snapshot remain decoder-only. */
internal data class SavedDecode(val uri: Uri, val fingerprint: String, val checkpoint: DecodeCheckpoint,
    val recognition: String? = null, val beforeFirstFrame: Boolean = false)

internal class DecodeResumeStore(context: Context) {
    private val preferences = context.getSharedPreferences("video_decode_resume", Context.MODE_PRIVATE)

    fun load(): SavedDecode? = try {
        readSaved()
    } catch (_: ClassCastException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun readSaved(): SavedDecode? {
        val uri = preferences.getString("uri", null) ?: return null
        val fingerprint = preferences.getString("sha256", null) ?: return null
        if (!fingerprint.matches(Regex("[0-9a-f]{64}")) || !preferences.contains("index") ||
            !preferences.contains("pts")
        ) return null
        val index = preferences.getLong("index", -1)
        if (index < 0 || index == Long.MAX_VALUE || !uri.startsWith("content://")) return null
        return SavedDecode(Uri.parse(uri), fingerprint, DecodeCheckpoint(index, preferences.getLong("pts", 0)),
            preferences.getString("recognition", null), preferences.getBoolean("beforeFirst", false))
    }

    fun save(saved: SavedDecode): Boolean = preferences.edit()
        .putString("uri", saved.uri.toString())
        .putString("sha256", saved.fingerprint)
        .putLong("index", saved.checkpoint.frameIndex)
        .putLong("pts", saved.checkpoint.presentationTimeUs)
        .putString("recognition", saved.recognition)
        .putBoolean("beforeFirst", saved.beforeFirstFrame)
        .commit()

    fun clear(): Boolean = preferences.edit().clear().commit()
}
