package com.example.iranplatereader.app.ui.batch

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.export.ZipExportLimits
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Local file integrity only. Neither image identity nor authenticity is inferred. */
internal enum class ReviewEvidenceStatus {
    INVALID,
    DISPLAY_ONLY_LEGACY_UNBOUND,
    VALID_LEGACY_BOUNDS_UNKNOWN,
    VALID_KNOWN_BOUNDS;

    val displayable: Boolean get() = this != INVALID
    val approvable: Boolean get() = this == VALID_LEGACY_BOUNDS_UNKNOWN || this == VALID_KNOWN_BOUNDS
}

internal class ReviewEvidenceException : IllegalArgumentException("Selected evidence files are invalid or unavailable")

private data class DecodedDimensions(val width: Int, val height: Int)

/** Keep allocations bounded; decode one image at a time and reject partial decodes.
 *  Existing camera/video evidence is smaller; the bound also allows legacy UHD images.
 */
private const val MAX_REVIEW_SIDE = 4096
private const val MAX_REVIEW_PIXELS = 4096L * 2160L

internal suspend fun verifyReviewEvidence(
    store: EvidenceStore,
    result: VehicleResultEntity?,
    observation: PlateObservationEntity?,
): ReviewEvidenceStatus = withContext(Dispatchers.IO) {
    if (result == null) return@withContext ReviewEvidenceStatus.INVALID
    // Explicitly unbound legacy DB references can be viewed but never approved/exported.
    // A non-null selected ID with a missing or inconsistent row is not legacy absence.
    val unboundLegacy = result.selectedObservationId == null && observation == null
    if (!unboundLegacy && (observation == null || result.selectedObservationId != observation.id ||
            result.trackId != observation.trackId)) return@withContext ReviewEvidenceStatus.INVALID
    try {
        val frameId = canonicalId(result.frameImageId)
        val cropId = canonicalId(result.cropImageId)
        require(frameId != cropId)
        if (observation != null) require(store.selectedPairConsistentWithArchive(observation.id, observation.trackId,
            observation.timestampTicks, frameId, cropId))
        val frame = decodeDimensions(store, frameId)
        val crop = decodeDimensions(store, cropId)
        // Reject obviously inverted roles even if coordinates were unavailable in a legacy record.
        require(crop.width <= frame.width && crop.height <= frame.height)
        val box = result.evidenceBox()
        if (box != null) {
            val expectedWidth = ((box.x2 - box.x1) * frame.width).roundToInt()
            val expectedHeight = ((box.y2 - box.y1) * frame.height).roundToInt()
            require(expectedWidth == crop.width && expectedHeight == crop.height)
        }
        when {
            unboundLegacy -> ReviewEvidenceStatus.DISPLAY_ONLY_LEGACY_UNBOUND
            box == null -> ReviewEvidenceStatus.VALID_LEGACY_BOUNDS_UNKNOWN
            else -> ReviewEvidenceStatus.VALID_KNOWN_BOUNDS
        }
    } catch (_: IOException) {
        ReviewEvidenceStatus.INVALID
    } catch (_: IllegalArgumentException) {
        ReviewEvidenceStatus.INVALID
    } catch (_: SecurityException) {
        ReviewEvidenceStatus.INVALID
    } catch (_: UnsupportedOperationException) {
        // A provider that cannot guarantee this bounded private read fails closed.
        ReviewEvidenceStatus.INVALID
    }
}

private fun canonicalId(raw: String?): EvidenceImageId {
    val text = requireNotNull(raw)
    val uuid = UUID.fromString(text)
    require(uuid.toString().equals(text, ignoreCase = true))
    return EvidenceImageId(uuid)
}

private fun decodeDimensions(store: EvidenceStore, id: EvidenceImageId): DecodedDimensions {
    val bitmap = decodeReviewBitmap(store, id, maxSide = null)
    try {
        return DecodedDimensions(bitmap.width, bitmap.height)
    } finally {
        bitmap.recycle()
    }
}

/** Only a bounded display derivative; a larger viewer shares this bitmap and never edits the JPEG.
 *  Called on an IO dispatcher by the preview UI. Missing/corrupt images remain unavailable.
 */
internal fun loadReviewPreview(store: EvidenceStore, id: String, thumbnail: Boolean): Bitmap? =
    try {
        decodeReviewBitmap(store, canonicalId(id), maxSide = if (thumbnail) 320 else 1280)
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    }

private fun decodeReviewBitmap(store: EvidenceStore, id: EvidenceImageId, maxSide: Int?): Bitmap {
    val source = store.openPrivateReviewImage(id) ?: throw ReviewEvidenceException()
    val bytes = source.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer, 0,
                minOf(buffer.size, ZipExportLimits.MAX_IMAGE_BYTES - output.size() + 1))
            if (count < 0) break
            require(count > 0 && output.size() + count <= ZipExportLimits.MAX_IMAGE_BYTES)
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
    require(bytes.size >= 4 &&
        bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() &&
        bytes[bytes.lastIndex - 1] == 0xff.toByte() && bytes.last() == 0xd9.toByte())
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
        require(info.mimeType == "image/jpeg")
        val size = info.size
        require(size.width in 1..MAX_REVIEW_SIDE && size.height in 1..MAX_REVIEW_SIDE &&
            size.width.toLong() * size.height <= MAX_REVIEW_PIXELS)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setOnPartialImageListener { false }
        val longest = maxOf(size.width, size.height)
        if (maxSide != null && longest > maxSide) {
            val scale = maxSide.toDouble() / longest
            decoder.setTargetSize((size.width * scale).roundToInt().coerceAtLeast(1),
                (size.height * scale).roundToInt().coerceAtLeast(1))
        }
    }
}
