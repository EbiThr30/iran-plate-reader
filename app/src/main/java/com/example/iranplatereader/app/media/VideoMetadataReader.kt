package com.example.iranplatereader.app.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.IOException

class VideoMetadataReader(private val context: Context) {
    @Throws(IOException::class, SecurityException::class, IllegalArgumentException::class)
    fun read(uri: Uri): VideoMetadata {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context.applicationContext, uri, null)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("video/")) continue
                if (!format.containsKey(MediaFormat.KEY_WIDTH) || !format.containsKey(MediaFormat.KEY_HEIGHT)) {
                    throw IOException("Video track has no dimensions")
                }
                return VideoMetadata(
                    mimeType = mime,
                    width = format.getInteger(MediaFormat.KEY_WIDTH),
                    height = format.getInteger(MediaFormat.KEY_HEIGHT),
                    durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        format.getLong(MediaFormat.KEY_DURATION)
                    } else {
                        null
                    },
                    rotationDegrees = if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                        format.getInteger(MediaFormat.KEY_ROTATION)
                    } else {
                        0
                    },
                )
            }
            throw IOException("No video track found")
        } finally {
            extractor.release()
        }
    }
}
