package com.example.iranplatereader.app.ui

import android.graphics.Bitmap
import android.graphics.Color
import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.export.ExportEvidenceImage
import com.example.iranplatereader.core.export.EvidenceImageSource
import com.example.iranplatereader.core.export.ZipDestination
import com.example.iranplatereader.core.export.ZipEvidenceAssociation
import com.example.iranplatereader.core.export.ZipExporter
import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import com.example.iranplatereader.feature.review.FakeReviewRepository
import com.example.iranplatereader.feature.review.ReviewViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewExportIntegrationTest {
    @Test
    fun editApproveAndExportOneSelectedRecord() {
        val record = VehicleResult(
            id = VehicleResultId.newId(),
            trackId = TrackId.newId(),
            selectedObservationId = null,
            originalOcrText = "نمونه",
            normalizedOcrText = "نمونه",
            plateText = "نمونه",
            confidence = 0.8,
            status = RecognitionStatus.NEEDS_REVIEW,
        )
        val saved = mutableListOf<VehicleResult>()
        val repository = object : FakeReviewRepository {
            override fun list() = listOf(record)
            override fun save(result: VehicleResult) { saved += result }
        }
        val viewModel = ReviewViewModel(repository)
        viewModel.updatePlate(record.id, "۱۲ب۳۴۵۶۷")
        viewModel.updateViolation(record.id, "توقف دوبله")
        viewModel.updateAddress(record.id, "تهران")
        assertTrue(viewModel.approve(record.id))

        val reviewed = saved.single()
        assertEquals("توقف دوبله", reviewed.violation)
        assertEquals("تهران", reviewed.address)
        assertEquals(RecognitionStatus.HUMAN_CONFIRMED, reviewed.status)

        val output = ByteArrayOutputStream()
        val association = ZipEvidenceAssociation(EvidenceImageId(UUID.randomUUID()), EvidenceImageId(UUID.randomUUID()))
        fun jpeg(color: Int): ByteArray {
            val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            return try {
                image.eraseColor(color)
                ByteArrayOutputStream().also { check(image.compress(Bitmap.CompressFormat.JPEG, 90, it)) }.toByteArray()
            } finally {
                image.recycle()
            }
        }
        val images = mapOf(association.bestFrame to jpeg(Color.RED), association.plateCrop to jpeg(Color.BLUE))
        val exporter = ZipExporter(
            object : ZipDestination { override fun openOutputStream() = output },
            EvidenceImageSource { id ->
                ExportEvidenceImage(
                    EvidenceImageFormat.JPEG,
                    ByteArrayInputStream(images.getValue(id)),
                )
            },
            mapOf(reviewed.id to association),
        )
        exporter.export(ExportSession(ProjectId.newId(), listOf(reviewed)))

        val entries = ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
        }
        assertTrue(entries.contains("PlateReport/report.csv"))
        assertTrue(entries.contains("PlateReport/report.json"))
        assertTrue(entries.contains("PlateReport/report.xlsx"))
        assertTrue(entries.contains("PlateReport/evidence/record_0001/best_frame.jpg"))
        assertTrue(entries.contains("PlateReport/evidence/record_0001/plate_crop.jpg"))
        assertArrayEquals(images.getValue(association.bestFrame), entries.getValue("PlateReport/evidence/record_0001/best_frame.jpg"))
        assertArrayEquals(images.getValue(association.plateCrop), entries.getValue("PlateReport/evidence/record_0001/plate_crop.jpg"))
    }
}
