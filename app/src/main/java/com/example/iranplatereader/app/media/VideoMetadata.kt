package com.example.iranplatereader.app.media

data class VideoMetadata(
    val mimeType: String,
    val width: Int,
    val height: Int,
    val durationUs: Long?,
    val rotationDegrees: Int,
) {
    init {
        require(mimeType.startsWith("video/"))
        require(width > 0 && height > 0)
        require(durationUs == null || durationUs >= 0)
        require(rotationDegrees in setOf(0, 90, 180, 270))
    }
}
