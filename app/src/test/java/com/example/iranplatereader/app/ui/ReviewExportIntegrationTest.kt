package com.example.iranplatereader.app.ui

import com.example.iranplatereader.core.export.EvidenceImageFormat
import com.example.iranplatereader.core.export.ExportEvidenceImage
import com.example.iranplatereader.core.export.EvidenceImageSource
import com.example.iranplatereader.core.export.ZipDestination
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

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
        val exporter = ZipExporter(
            object : ZipDestination { override fun openOutputStream() = output },
            EvidenceImageSource {
                ExportEvidenceImage(
                    EvidenceImageFormat.PNG,
                    ByteArrayInputStream(byteArrayOf(1, 2, 3)),
                )
            },
        )
        exporter.export(ExportSession(ProjectId.newId(), listOf(reviewed)))

        val entries = ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name }.toSet()
        }
        assertTrue(entries.contains("PlateReport/report.csv"))
        assertTrue(entries.contains("PlateReport/report.json"))
        assertTrue(entries.contains("PlateReport/evidence/record_1/best_frame.jpg"))
        assertTrue(entries.contains("PlateReport/evidence/record_1/plate_crop.jpg"))
    }
}
