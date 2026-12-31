package com.example.iranplatereader.app.media

/** Only options supported by the existing offline video pipeline. The neural input remains 640x640. */
internal enum class VideoSampling(val intervalUs: Long, val label: String) {
    DETAIL(100_000, "جزئیات بیشتر — حداکثر ۱۰ فریم در ثانیه"),
    STANDARD(200_000, "متعادل — حداکثر ۵ فریم در ثانیه"),
    ECONOMY(500_000, "پردازش سبک‌تر — حداکثر ۲ فریم در ثانیه"),
}

internal enum class EvidenceResolution(val maxSide: Int, val label: String) {
    STANDARD(640, "تا ۶۴۰ پیکسل"),
    DETAIL(MAX_EVIDENCE_PREVIEW_SIDE, "تا ۱۲۸۰ پیکسل"),
}

internal data class VideoProcessingOptions(
    val sampling: VideoSampling = VideoSampling.STANDARD,
    val evidenceResolution: EvidenceResolution = EvidenceResolution.DETAIL,
)

internal fun videoSampleDue(lastUs: Long?, nextUs: Long, intervalUs: Long): Boolean =
    lastUs == null || (nextUs >= lastUs && nextUs - lastUs >= intervalUs)
