package com.example.iranplatereader.core.export

import com.example.iranplatereader.core.model.ExportSession
import com.example.iranplatereader.core.model.ObservationId
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory

class ZipExporterTest {
    private fun record(index: Int): VehicleResult = VehicleResult(
        id = VehicleResultId.newId(),
        trackId = TrackId.newId(),
        selectedObservationId = null,
        originalOcrText = "raw-$index",
        normalizedOcrText = "plate-$index",
        plateText = "پلاک,$index",
        confidence = 0.8,
        status = RecognitionStatus.NEEDS_REVIEW,
        reviewedAt = Instant.parse("2026-03-01T10:20:30Z"),
        violation = "توقف دوبله",
        address = "تهران",
        gpsLat = 35.7,
        gpsLon = 51.4,
    )

    @Test
    fun structuredHistorySidecarsPreserveSelectionTimeOrderAndFormulaSafety() {
        val firstId = ObservationId.newId()
        val secondId = ObservationId.newId()
        val thirdId = ObservationId.newId()
        val first = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED, selectedObservationId = secondId)
        val second = record(2).copy(status = RecognitionStatus.HUMAN_CONFIRMED, selectedObservationId = thirdId)
        val unselected = record(99)
        val base = SourceTimebase(1, 1_000_000)
        val firstPair = association().copy(observationCount = 2, observations = listOf(
            ZipObservationRow(firstId, SourceTimestamp(1234, base), "=formula,\"آ\"", null, .3, "needs_review"),
            ZipObservationRow(secondId, SourceTimestamp(1357, base), "آب", "آب", .8, "needs_review"),
        ), decisionHistory = listOf(ZipDuplicateDecisionRow(1, "MERGE", 100), ZipDuplicateDecisionRow(1, "UNDO", 200)))
        val secondPair = association().copy(observationCount = 1, observations = listOf(
            ZipObservationRow(thirdId, SourceTimestamp(2468, base), "نو", null, .5, "needs_review"),
        ), decisionHistory = listOf(ZipDuplicateDecisionRow(1, "MERGE", 100), ZipDuplicateDecisionRow(1, "UNDO", 200),
            ZipDuplicateDecisionRow(2, "KEEP_SEPARATE", 300)))
        val pairs = mapOf(first.id to firstPair, second.id to secondPair)
        val evidence = mapOf(firstPair.bestFrame to jpeg(Color.RED), firstPair.plateCrop to jpeg(Color.BLUE),
            secondPair.bestFrame to jpeg(Color.GREEN), secondPair.plateCrop to jpeg(Color.YELLOW))
        val session = ExportSession(ProjectId.newId(), listOf(first, second))
        val bytes = ByteArrayOutputStream()
        val result = ZipExporter(destination(bytes), source(evidence), pairs).exportStreaming(session)
        val entries = unzip(bytes.toByteArray())
        assertEquals(13, result.fileCount)
        for (entry in listOf("Observations.csv", "DuplicateDecisions.csv")) {
            assertArrayEquals(CsvExportContract.utf8BomBytes, entries.getValue("PlateReport/$entry").copyOfRange(0, 3))
        }
        val observations = entries.getValue("PlateReport/Observations.csv").toText().removePrefix("\uFEFF").lines()
        assertEquals(listOf(
            "recordId,trackId,observationId,selected,relativeTime,ticks,timebaseNumerator,timebaseDenominator,rawOcr,normalizedOcr,confidence,status",
            "${first.id},${first.trackId},$firstId,false,PT0.001S,1234,1,1000000,\"'=formula,\"\"آ\"\"\",,0.3,needs_review",
            "${first.id},${first.trackId},$secondId,true,PT0.001S,1357,1,1000000,آب,آب,0.8,needs_review",
            "${second.id},${second.trackId},$thirdId,true,PT0.002S,2468,1,1000000,نو,,0.5,needs_review",
        ), observations)
        val decisions = entries.getValue("PlateReport/DuplicateDecisions.csv").toText().removePrefix("\uFEFF").lines()
        assertEquals(listOf("recordId,trackId,pair,action,decidedAtEpochMillis",
            "${first.id},${first.trackId},pair-1,MERGE,100", "${first.id},${first.trackId},pair-1,UNDO,200",
            "${second.id},${second.trackId},pair-1,MERGE,100", "${second.id},${second.trackId},pair-1,UNDO,200",
            "${second.id},${second.trackId},pair-2,KEEP_SEPARATE,300"), decisions)
        assertFalse((observations + decisions).any { it.contains(unselected.id.toString()) })
        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        assertTrue(workbook.getValue("xl/worksheets/sheet1.xml").toText().contains("rightToLeft=\"1\""))

        // The exporter also rejects any extra association before opening a destination.
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), source(evidence), pairs + (unselected.id to association()))
                .exportStreaming(session)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), source(evidence),
                pairs + (first.id to firstPair.copy(observations = firstPair.observations.dropLast(1), observationCount = 1)))
                .exportStreaming(session)
        }
    }

    @Test
    fun `selected frame timestamp must match exact selected observation even at equal rounded time`() {
        val id = ObservationId.newId()
        val record = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED, selectedObservationId = id)
        val base = SourceTimebase(1, 1_000_000)
        val projectSource = com.example.iranplatereader.core.model.ProjectSource(
            com.example.iranplatereader.core.model.SourceKind.VIDEO_FILE, "synthetic", base)
        val selected = SourceTimestamp(1357, base)
        val stale = SourceTimestamp(1234, base)
        assertEquals(selected.toIso8601Duration(), stale.toIso8601Duration())
        val pair = association().copy(observationCount = 1,
            observations = listOf(ZipObservationRow(id, selected, "synthetic", null, .8, "needs_review")),
            frameTimestamp = ExportTimestamp.fromSource(stale, projectSource))
        val images = mapOf(pair.bestFrame to jpeg(Color.RED), pair.plateCrop to jpeg(Color.BLUE))
        val session = ExportSession(ProjectId.newId(), listOf(record))
        val unopened = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream = error("Mismatched timestamp opened destination")
        }
        val invalid = ZipExporter(unopened, source(images), mapOf(record.id to pair))
        assertThrows(IllegalArgumentException::class.java) { invalid.exportCsv(session) }
        assertThrows(IllegalArgumentException::class.java) { invalid.exportWorkbookStreaming(session) }
        assertThrows(IllegalArgumentException::class.java) { invalid.exportStreaming(session) }
        val matching = pair.copy(frameTimestamp = ExportTimestamp.fromSource(selected, projectSource))
        val output = ByteArrayOutputStream()
        ZipExporter(destination(output), source(images), mapOf(record.id to matching)).exportStreaming(session)
        assertTrue(unzip(output.toByteArray()).getValue("PlateReport/report.json").toText().contains("\"frameTicks\":\"1357\""))
    }

    @Test
    fun `streaming staged export rejects decodable evidence that changes between passes`() {
        val approved = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val pair = association()
        val session = ExportSession(ProjectId.newId(), listOf(approved))
        // ZIP writes the pair three times (preflight, inner workbook, outer archive),
        // standalone XLSX twice. Mutate the last read in each case.
        for ((format, mutateOn) in listOf("xlsx" to 2, "zip" to 2, "zip" to 3)) {
            val cache = java.nio.file.Files.createTempDirectory("changed-evidence-stage-").toFile()
            try {
                var frameOpens = 0
                var openedDestination = false
                val evidence = EvidenceImageSource { id ->
                    val bytes = if (id == pair.bestFrame) {
                        frameOpens++
                        jpeg(if (frameOpens >= mutateOn) Color.GREEN else Color.RED)
                    } else jpeg(Color.BLUE)
                    ExportEvidenceImage(EvidenceImageFormat.JPEG, bytes.inputStream())
                }
                val failure = assertThrows(IllegalStateException::class.java) {
                    StagedFileExport.write(cache, destination = {
                        openedDestination = true
                        error("Changed evidence must not reach selected document")
                    }, verifyZip = true) { open ->
                        val target = object : ZipDestination {
                            override fun openOutputStream() = open()
                        }
                        val exporter = ZipExporter(target, evidence, mapOf(approved.id to pair))
                        if (format == "xlsx") exporter.exportWorkbookStreaming(session) else exporter.exportStreaming(session)
                    }
                }
                assertEquals("Evidence changed after export preflight", failure.message)
                assertFalse(openedDestination)
                assertEquals(0, cache.listFiles()!!.size)
            } finally { cache.deleteRecursively() }
        }
    }

    @Test
    fun completeLongHistoriesFitExcelCellsAndKeepImagePositions() {
        val record = record(7).copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val observations = (1..4000).joinToString("|") { "observation-$it" }
        val actions = "pair-1:MERGE@1 | pair-1:UNDO@2 | ".repeat(1200)
        val evidence = association().copy(observationTimes = observations, duplicateDecisions = actions)
        val images = mapOf(evidence.bestFrame to jpeg(Color.RED), evidence.plateCrop to jpeg(Color.BLUE))
        val session = ExportSession(ProjectId.newId(), listOf(record))
        val output = ByteArrayOutputStream()
        ZipExporter(destination(output), source(images), mapOf(record.id to evidence)).exportStreaming(session)
        val entries = unzip(output.toByteArray())
        val csv = entries.getValue("PlateReport/report.csv").toText()
        assertTrue(csv.contains(observations))
        assertTrue(csv.contains(actions))
        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        val sheet = parseXml(workbook.getValue("xl/worksheets/sheet1.xml"))
        val cells = sheet.getElementsByTagNameNS("http://schemas.openxmlformats.org/spreadsheetml/2006/main", "c")
        val values = (0 until cells.length).associate { i ->
            val cell = cells.item(i) as Element
            assertTrue(cell.textContent.length <= 32767)
            cell.getAttribute("r") to cell.textContent
        }
        assertEquals(actions, values.getValue("AA2") + values.getValue("AC2"))
        assertEquals(observations, values.getValue("AB2") + values.getValue("AD2") + values.getValue("AE2"))
        assertArrayEquals(images.getValue(evidence.bestFrame), workbook.getValue("xl/media/image1.jpg"))
    }

    @Test
    fun `standalone workbook embeds the matching pair and source time`() {
        val output = ByteArrayOutputStream()
        val record = record(1)
        val timebase = com.example.iranplatereader.core.model.SourceTimebase(1, 1_000_000)
        val kind = com.example.iranplatereader.core.model.SourceKind.VIDEO_FILE
        val projectSource = com.example.iranplatereader.core.model.ProjectSource(kind, "synthetic.mp4", timebase)
        val time = ExportTimestamp.fromSource(
            com.example.iranplatereader.core.model.SourceTimestamp(1_250_000, timebase), projectSource,
        )
        val pair = association().copy(sourceKind = kind, frameTimestamp = time)
        val frame = jpeg(Color.RED)
        val crop = jpeg(Color.BLUE)
        val images = mapOf(pair.bestFrame to frame, pair.plateCrop to crop)
        val exporter = ZipExporter(destination(output), source(images), mapOf(record.id to pair))
        val session = ExportSession(ProjectId.newId(), listOf(record))
        assertEquals(exporter.exportWorkbook(session), output.size().toLong())
        val workbook = unzip(output.toByteArray())
        assertArrayEquals(frame, workbook.getValue("xl/media/image1.jpg"))
        assertArrayEquals(crop, workbook.getValue("xl/media/image2.jpg"))
        val worksheet = workbook.getValue("xl/worksheets/sheet1.xml")
        parseXml(worksheet)
        val xml = worksheet.toText()
        assertTrue(xml.contains("توقف دوبله"))
        assertTrue(xml.contains(kind.name))
        assertTrue(xml.contains(time.toIso8601Value()))
    }

    @Test
    fun `manual selected table metadata agrees across CSV standalone workbook and ZIP`() {
        val records = listOf(
            record(1).copy(plateText = "MARKER_A", originalOcrText = "rawA",
                violation = "manual-category-A", address = "\u00a0=formula",
                gpsLat = null, gpsLon = null, status = RecognitionStatus.HUMAN_CONFIRMED),
            record(2).copy(plateText = "MARKER_B", originalOcrText = "rawB",
                violation = "manual-category-B", address = "manual-address-B",
                gpsLat = null, gpsLon = null, status = RecognitionStatus.HUMAN_CONFIRMED),
        )
        val timebase = com.example.iranplatereader.core.model.SourceTimebase(1, 1_000_000)
        val kind = com.example.iranplatereader.core.model.SourceKind.VIDEO_FILE
        val projectSource = com.example.iranplatereader.core.model.ProjectSource(kind, "synthetic.mp4", timebase)
        val firstTime = ExportTimestamp.fromSource(
            com.example.iranplatereader.core.model.SourceTimestamp(1_250_000, timebase), projectSource,
        )
        val firstPair = association().copy(sourceKind = kind, frameTimestamp = firstTime)
        val secondPair = association() // Source kind and frame timestamp genuinely unknown.
        val pairs = mapOf(records[0].id to firstPair, records[1].id to secondPair)
        val images = mapOf(firstPair.bestFrame to jpeg(Color.RED), firstPair.plateCrop to jpeg(Color.BLUE),
            secondPair.bestFrame to jpeg(Color.GREEN), secondPair.plateCrop to jpeg(Color.YELLOW))
        val session = ExportSession(ProjectId.newId(), records)
        val standaloneCsv = ByteArrayOutputStream()
        val standaloneWorkbook = ByteArrayOutputStream()
        val archive = ByteArrayOutputStream()
        ZipExporter(destination(standaloneCsv), source(images), pairs).exportCsv(session)
        ZipExporter(destination(standaloneWorkbook), source(images), pairs).exportWorkbook(session)
        ZipExporter(destination(archive), source(images), pairs).exportStreaming(session)
        val zip = unzip(archive.toByteArray())

        // The fixture uses no comma/quote/newline in these cell values.
        fun csvRows(bytes: ByteArray) = bytes.toText().removePrefix("\uFEFF").lines().map { it.split(',') }
        val csv = csvRows(standaloneCsv.toByteArray())
        val zippedCsv = csvRows(zip.getValue("PlateReport/report.csv"))
        assertEquals(csv[0], zippedCsv[0])
        assertEquals(3, csv.size)
        val header = csv[0]
        fun col(name: String): Int = header.indexOf(name).also { assertTrue(it >= 0) }
        fun cell(row: List<String>, name: String) = row[col(name)]
        val evidenceColumn = col("نام فایل مدرک")
        for (i in 1..2) {
            assertEquals(header.size, csv[i].size)
            assertEquals(header.size, zippedCsv[i].size)
            assertEquals(csv[i].filterIndexed { index, _ -> index != evidenceColumn },
                zippedCsv[i].filterIndexed { index, _ -> index != evidenceColumn })
            assertEquals("", cell(csv[i], "نام فایل مدرک"))
            assertTrue(cell(zippedCsv[i], "نام فایل مدرک").contains("evidence/record_"))
            assertEquals("", cell(csv[i], "تاریخ"))
            assertEquals("", cell(csv[i], "ساعت"))
            assertEquals("", cell(csv[i], "مختصات GPS"))
        }
        assertEquals("manual-category-A", cell(csv[1], "نوع تخلف"))
        assertEquals("'\u00a0=formula", cell(csv[1], "آدرس"))
        assertEquals(kind.name, cell(csv[1], "نوع منبع"))
        assertEquals("PT1.250S", cell(csv[1], "زمان فریم در منبع"))
        assertEquals("1250000", cell(csv[1], "تیک فریم در منبع"))
        assertEquals("1", cell(csv[1], "صورت مبنای زمان"))
        assertEquals("1000000", cell(csv[1], "مخرج مبنای زمان"))
        assertEquals(firstPair.bestFrame.toString(), cell(csv[1], "شناسه فریم"))
        assertEquals(firstPair.plateCrop.toString(), cell(csv[1], "شناسه برش"))
        assertEquals("", cell(csv[2], "نوع منبع"))
        assertEquals("", cell(csv[2], "زمان فریم در منبع"))

        val workbooks = listOf(unzip(standaloneWorkbook.toByteArray()), unzip(zip.getValue("PlateReport/report.xlsx")))
        for (workbook in workbooks) {
            val sheet = parseXml(workbook.getValue("xl/worksheets/sheet1.xml"))
            val namespace = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
            val cells = sheet.getElementsByTagNameNS(namespace, "c")
            val values = (0 until cells.length).associate { index ->
                val element = cells.item(index) as Element
                element.getAttribute("r") to element.textContent
            }
            // Existing columns D/E, G/H and P are stable; formula-like values are inline text, not formulas.
            assertEquals("manual-category-A", values["D2"])
            assertEquals("\u00a0=formula", values["E2"])
            assertFalse(values.containsKey("G2"))
            assertFalse(values.containsKey("H2"))
            assertEquals("PT1.250S", values["P2"])
            assertEquals("1250000", values["Q2"])
            assertFalse(values.containsKey("P3"))
            assertEquals(0, sheet.getElementsByTagNameNS(namespace, "f").length)
            assertArrayEquals(images.getValue(firstPair.bestFrame), workbook.getValue("xl/media/image1.jpg"))
            assertArrayEquals(images.getValue(firstPair.plateCrop), workbook.getValue("xl/media/image2.jpg"))
            assertArrayEquals(images.getValue(secondPair.bestFrame), workbook.getValue("xl/media/image3.jpg"))
            assertArrayEquals(images.getValue(secondPair.plateCrop), workbook.getValue("xl/media/image4.jpg"))
        }
        val json = zip.getValue("PlateReport/report.json").toText()
        assertTrue(json.contains("\"frameTimebaseDenominator\":\"1000000\""))
        assertTrue(json.contains("\"frameTime\":\"PT1.250S\""))
        assertTrue(json.contains("\"frameTime\":null"))
        assertFalse(json.contains("synthetic.mp4"))
    }

    @Test
    fun `standalone CSV rejects nonapproved or missing evidence before opening destination`() {
        val record = record(1)
        val pair = association()
        var opened = false
        val output = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        val exporter = ZipExporter(output, EvidenceImageSource { null }, mapOf(record.id to pair))
        assertThrows(IllegalArgumentException::class.java) {
            exporter.exportCsv(ExportSession(ProjectId.newId(), listOf(record)))
        }
        assertThrows(IllegalStateException::class.java) {
            exporter.exportCsv(ExportSession(ProjectId.newId(), listOf(record.copy(status = RecognitionStatus.HUMAN_CONFIRMED))))
        }
        assertFalse(opened)
    }

    @Test
    fun `archive and workbook preserve explicit image associations and linked data`() {
        val output = ByteArrayOutputStream()
        val records = listOf(record(1), record(2))
        val first = association()
        val second = association()
        val associations = mapOf(records[0].id to first, records[1].id to second)
        val images = linkedMapOf(
            first.bestFrame to jpeg(Color.RED),
            first.plateCrop to jpeg(Color.GREEN),
            second.bestFrame to jpeg(Color.BLUE),
            second.plateCrop to jpeg(Color.YELLOW),
        )
        val requested = mutableListOf<EvidenceImageId>()
        val source = EvidenceImageSource { id ->
            requested += id
            ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(images.getValue(id)))
        }
        val session = ExportSession(ProjectId.newId(), records)
        val result = ZipExporter(destination(output), source, associations).export(session)
        System.getenv("PLATE_EXPORT_TEST_ARCHIVE")?.let { File(it).writeBytes(output.toByteArray()) }

        val entries = unzip(output.toByteArray())
        val expectedEvidence = records.indices.flatMap { index ->
            val prefix = "PlateReport/evidence/record_${(index + 1).toString().padStart(4, '0')}"
            listOf("$prefix/best_frame.jpg", "$prefix/plate_crop.jpg", "$prefix/metadata.json")
        }
        assertTrue(entries.keys.containsAll(expectedEvidence))
        assertTrue(entries.containsKey("PlateReport/README.txt"))
        assertTrue(entries.containsKey("PlateReport/session/session_metadata.json"))
        assertEquals(images.keys.toList(), requested)
        listOf(expectedEvidence[0], expectedEvidence[1], expectedEvidence[3], expectedEvidence[4])
            .zip(images.values).forEach { (path, image) ->
                assertArrayEquals(image, entries.getValue(path))
            }
        assertEquals(output.size().toLong(), result.sizeBytes)
        assertEquals(7 + expectedEvidence.size, result.fileCount)

        val csv = entries.getValue("PlateReport/report.csv")
        assertArrayEquals(CsvExportContract.utf8BomBytes, csv.copyOfRange(0, 3))
        val csvText = String(csv, 3, csv.size - 3, StandardCharsets.UTF_8)
        assertTrue(csvText.contains("evidence/record_0001/best_frame.jpg;evidence/record_0001/plate_crop.jpg"))
        assertTrue(csvText.contains("پلاک,1"))
        assertFalse(csvText.contains("2026-03-01"))
        assertFalse(csvText.contains("LIVE_OR_VIDEO"))
        val reportJson = entries.getValue("PlateReport/report.json").toText()
        val recordMetadata = entries.getValue(expectedEvidence[2]).toText()
        val sessionMetadata = entries.getValue("PlateReport/session/session_metadata.json").toText()
        assertTrue(reportJson.contains(records[0].id.toString()))
        assertTrue(reportJson.contains("evidence/record_0001/best_frame.jpg"))
        assertTrue(recordMetadata.contains("evidence/record_0001/plate_crop.jpg"))
        assertTrue(recordMetadata.contains("توقف دوبله"))
        assertTrue(recordMetadata.contains("\"reviewedAt\":\"2026-03-01T10:20:30Z\""))
        assertTrue(sessionMetadata.contains("\"recordCount\":\"2\""))

        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        workbook.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }
            .values.forEach { parseXml(it) }
        assertTrue(workbook.keys.containsAll(listOf(
            "[Content_Types].xml", "xl/workbook.xml", "xl/worksheets/sheet1.xml",
            "xl/worksheets/_rels/sheet1.xml.rels", "xl/drawings/drawing1.xml",
            "xl/drawings/_rels/drawing1.xml.rels",
        )))
        val worksheet = parseXml(workbook.getValue("xl/worksheets/sheet1.xml"))
        val cells = worksheet.getElementsByTagNameNS(
            "http://schemas.openxmlformats.org/spreadsheetml/2006/main", "t",
        )
        val values = (0 until cells.length).map { cells.item(it).textContent }
        assertTrue(values.contains("پلاک,1"))
        assertTrue(values.contains("توقف دوبله"))
        assertTrue(values.contains(records[1].id.toString()))
        assertTrue(values.any { it.contains("evidence/record_0001/best_frame.jpg") })
        assertFalse(values.contains("LIVE_OR_VIDEO"))
        assertFalse(values.contains("2026-03-01"))
        val drawing = parseXml(workbook.getValue("xl/drawings/drawing1.xml"))
        val anchors = drawing.getElementsByTagNameNS(
            "http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing", "oneCellAnchor",
        )
        val blips = drawing.getElementsByTagNameNS(
            "http://schemas.openxmlformats.org/drawingml/2006/main", "blip",
        )
        assertEquals(4, anchors.length)
        assertEquals(setOf("rId1", "rId2", "rId3", "rId4"), (0 until blips.length).map {
            (blips.item(it) as Element).getAttributeNS(
                "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed",
            )
        }.toSet())
        assertTrue(workbook.getValue("xl/drawings/_rels/drawing1.xml.rels").toText()
            .contains("Target=\"../media/image4.jpg\""))
        images.values.forEachIndexed { index, image ->
            assertArrayEquals(image, workbook.getValue("xl/media/image${index + 1}.jpg"))
            assertTrue(ImageIO.read(ByteArrayInputStream(image)) != null)
        }
    }

    @Test
    fun `swapping explicit roles changes only the corresponding output bytes`() {
        val record = record(1)
        val association = association()
        val frame = jpeg(Color.RED)
        val crop = jpeg(Color.BLUE)
        val images = mapOf(association.bestFrame to frame, association.plateCrop to crop)
        val swapped = ZipEvidenceAssociation(association.plateCrop, association.bestFrame)
        val output = ByteArrayOutputStream()
        ZipExporter(destination(output), source(images), mapOf(record.id to swapped))
            .export(ExportSession(ProjectId.newId(), listOf(record)))
        val entries = unzip(output.toByteArray())
        assertArrayEquals(crop, entries.getValue("PlateReport/evidence/record_0001/best_frame.jpg"))
        assertArrayEquals(frame, entries.getValue("PlateReport/evidence/record_0001/plate_crop.jpg"))
        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        assertArrayEquals(crop, workbook.getValue("xl/media/image1.jpg"))
        assertArrayEquals(frame, workbook.getValue("xl/media/image2.jpg"))
    }

    @Test
    fun `missing extra duplicate or reused associations fail before opening destination`() {
        val first = record(1)
        val second = record(2)
        val a = association()
        val session = ExportSession(ProjectId.newId(), listOf(first, second))
        var opened = false
        val destination = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        listOf(
            emptyMap(),
            mapOf(first.id to a),
            mapOf(first.id to a, second.id to a),
            mapOf(first.id to a, second.id to association(), VehicleResultId.newId() to association()),
        ).forEach { associations ->
            assertThrows(IllegalArgumentException::class.java) {
                ZipExporter(destination, evidenceAssociations = associations).export(session)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(destination, evidenceAssociations = mapOf(first.id to a))
                .export(ExportSession(ProjectId.newId(), listOf(first, first)))
        }
        assertFalse(opened)
    }

    @Test
    fun `missing malformed unsupported and oversized images fail closed`() {
        val record = record(1)
        val associations = mapOf(record.id to association())
        val session = ExportSession(ProjectId.newId(), listOf(record))
        val missing = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), evidenceAssociations = associations).export(session)
        }
        assertTrue(missing.message.orEmpty().contains("image source is unavailable"))
        val missingImage = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource { null }, associations).export(session)
        }
        assertTrue(missingImage.message.orEmpty().contains("image was not found"))
        val unsupported = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                ExportEvidenceImage(EvidenceImageFormat.PNG, ByteArrayInputStream(byteArrayOf(1, 2, 3)))
            }, associations).export(session)
        }
        assertTrue(unsupported.message.orEmpty().contains("JPEG is required"))
        val badMarkers = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(byteArrayOf(1, 2, 3)))
            }, associations).export(session)
        }
        assertTrue(badMarkers.message.orEmpty().contains("JPEG boundary markers"))
        val tooLarge = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                ExportEvidenceImage(
                    EvidenceImageFormat.JPEG,
                    ByteArrayInputStream(ByteArray(ZipExportLimits.MAX_IMAGE_BYTES + 1)),
                )
            }, associations).export(session)
        }
        assertTrue(tooLarge.message.orEmpty().contains("byte limit"))
    }

    @Test
    fun `total evidence budget applies across multiple images`() {
        val records = (1..3).map(::record)
        val associations = records.associate { it.id to association() }
        val image = ByteArray(ZipExportLimits.MAX_IMAGE_BYTES).apply {
            this[0] = 0xff.toByte()
            this[1] = 0xd8.toByte()
            this[size - 2] = 0xff.toByte()
            this[size - 1] = 0xd9.toByte()
        }
        val error = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(image))
            }, associations).export(ExportSession(ProjectId.newId(), records))
        }
        assertTrue(error.message.orEmpty().contains("byte limit"))
    }

    @Test
    fun `expected IO failures are sanitized and unexpected failures propagate`() {
        val record = record(1)
        val associations = mapOf(record.id to association())
        val session = ExportSession(ProjectId.newId(), listOf(record))
        val error = assertThrows(IllegalStateException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                throw IOException("private path and plate")
            }, associations).export(session)
        }
        assertEquals("Cannot export record 1 best_frame.jpg: image read failed", error.message)
        assertEquals(null, error.cause)
        val unexpected = UnsupportedOperationException("unexpected")
        assertSame(unexpected, assertThrows(UnsupportedOperationException::class.java) {
            ZipExporter(destination(ByteArrayOutputStream()), EvidenceImageSource {
                throw unexpected
            }, associations).export(session)
        })
    }

    @Test
    fun `CSV neutralizes formulas while JSON preserves text and XML rejects illegal characters`() {
        val records = listOf("=formula", "+formula", "-formula", "@formula", "\tformula", "  =formula")
            .mapIndexed { index, value -> record(index).copy(originalOcrText = value) }
        val associations = records.associate { it.id to association() }
        val jpeg = jpeg(Color.RED)
        val output = ByteArrayOutputStream()
        ZipExporter(destination(output), EvidenceImageSource {
            ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(jpeg))
        }, associations).export(ExportSession(ProjectId.newId(), records))
        val entries = unzip(output.toByteArray())
        val csv = entries.getValue("PlateReport/report.csv").toText()
        listOf("'=formula", "'+formula", "'-formula", "'@formula", "'\tformula", "'  =formula")
            .forEach { assertTrue(csv.contains(it)) }
        val json = entries.getValue("PlateReport/report.json").toText()
        assertTrue(json.contains("\"rawOcr\":\"=formula\""))
        assertTrue(json.contains("\"rawOcr\":\"\\tformula\""))

        val invalid = record(1).copy(originalOcrText = "raw\u000btext")
        var opened = false
        val destination = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(destination, evidenceAssociations = mapOf(invalid.id to association()))
                .export(ExportSession(ProjectId.newId(), listOf(invalid)))
        }
        assertFalse(opened)
    }

    @Test
    fun `empty archive still contains report packages and missing destination fails`() {
        val output = ByteArrayOutputStream()
        val result = ZipExporter(destination(output)).export(ExportSession(ProjectId.newId(), emptyList()))
        val entries = unzip(output.toByteArray())
        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        assertTrue(workbook.getValue("xl/worksheets/sheet1.xml").toText().contains("شماره پلاک"))
        assertEquals(output.size().toLong(), result.sizeBytes)
        val error = assertThrows(IllegalStateException::class.java) {
            ZipExporter(object : ZipDestination { override fun openOutputStream() = null })
                .export(ExportSession(ProjectId.newId(), emptyList()))
        }
        assertTrue(error.message.orEmpty().contains("destination"))
    }

    @Test
    fun `streaming archive exceeds legacy aggregate budget without losing pairs or workbook`() {
        val records = (1..3).map {
            record(it).copy(status = RecognitionStatus.HUMAN_CONFIRMED, plateText = "../row/$it")
        }
        val associations = records.associate { it.id to association() }
        val ids = associations.values.flatMap { listOf(it.bestFrame, it.plateCrop) }
        val imageSize = 1_500_000
        val opens = mutableMapOf<EvidenceImageId, Int>()
        val source = EvidenceImageSource { id ->
            opens[id] = opens.getOrDefault(id, 0) + 1
            val bytes = ByteArray(imageSize) { ids.indexOf(id).toByte() }
            bytes[0] = 0xff.toByte()
            bytes[1] = 0xd8.toByte()
            bytes[imageSize - 2] = 0xff.toByte()
            bytes[imageSize - 1] = 0xd9.toByte()
            ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(bytes))
        }
        val output = ByteArrayOutputStream()
        val destination = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                assertEquals(ids.associateWith { 1 }, opens)
                return output
            }
        }
        val result = ZipExporter(destination, source, associations)
            .exportStreaming(ExportSession(ProjectId.newId(), records))
        assertEquals(16, result.fileCount)
        assertEquals(output.size().toLong(), result.sizeBytes)
        assertEquals(ids.associateWith { 3 }, opens)

        val entries = unzip(output.toByteArray())
        assertFalse(entries.keys.any { it.split('/').contains("..") || it.contains("row") })
        val workbook = unzip(entries.getValue("PlateReport/report.xlsx"))
        parseXml(workbook.getValue("xl/worksheets/sheet1.xml"))
        assertTrue(entries.getValue("PlateReport/report.csv").toText().contains("../row/1"))
        assertTrue(entries.getValue("PlateReport/report.json").toText().contains("../row/3"))
        records.indices.forEach { index ->
            val prefix = "PlateReport/evidence/record_000${index + 1}"
            val frame = entries.getValue("$prefix/best_frame.jpg")
            val crop = entries.getValue("$prefix/plate_crop.jpg")
            assertEquals(imageSize, frame.size)
            assertEquals(imageSize, crop.size)
            assertEquals((index * 2).toByte(), frame[2])
            assertEquals((index * 2 + 1).toByte(), crop[2])
            assertArrayEquals(frame, workbook.getValue("xl/media/image${index * 2 + 1}.jpg"))
            assertArrayEquals(crop, workbook.getValue("xl/media/image${index * 2 + 2}.jpg"))
        }
        assertTrue(imageSize * ids.size > ZipExportLimits.MAX_TOTAL_IMAGE_BYTES)
    }

    @Test
    fun `large staged ZIP contains 301 approved records and valid nested workbook with every evidence pair`() {
        val records = (1..301).map { index ->
            record(index).copy(status = RecognitionStatus.HUMAN_CONFIRMED,
                violation = "synthetic violation $index", address = "نشانی آزمایشی $index")
        }
        val pairs = records.associate { it.id to association() }
        val ids = records.flatMap { with(pairs.getValue(it.id)) { listOf(bestFrame, plateCrop) } }
        // Distinct deterministic decodable JPEGs. Both copies (the outer archive
        // and embedded workbook) must fit the actual app's 64 MiB staging cap.
        val images = ids.mapIndexed { index, id ->
            val random = java.util.Random(10_000L + index)
            val bitmap = BufferedImage(220, 180, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until bitmap.width) for (y in 0 until bitmap.height) {
                bitmap.setRGB(x, y, random.nextInt())
            }
            id to ByteArrayOutputStream().also {
                check(ImageIO.write(bitmap, "jpg", it))
            }.toByteArray()
        }.toMap()
        val totalImageBytes = images.values.sumOf { it.size.toLong() }
        assertTrue(totalImageBytes > ZipExportLimits.MAX_TOTAL_IMAGE_BYTES)
        val root = java.nio.file.Files.createTempDirectory("lpi-large-reviewed-zip-").toFile()
        try {
            val cache = File(root, "cache").apply { check(mkdir()) }
            val archive = File(root, "reviewed.zip")
            val workbook = File(root, "reviewed.xlsx")
            val opens = mutableMapOf<EvidenceImageId, Int>()
            var destinationOpened = false
            val source = EvidenceImageSource { id ->
                opens[id] = opens.getOrDefault(id, 0) + 1
                ExportEvidenceImage(EvidenceImageFormat.JPEG, images.getValue(id).inputStream())
            }
            val result = StagedFileExport.write(cache, destination = {
                assertFalse(destinationOpened)
                destinationOpened = true
                assertEquals(ids.associateWith { 3 }, opens)
                archive.outputStream()
            }, verifyZip = true) { openStage ->
                val target = object : ZipDestination {
                    override fun openOutputStream() = openStage()
                }
                ZipExporter(target, source, pairs).exportStreaming(ExportSession(ProjectId.newId(), records))
            }
            assertTrue(destinationOpened)
            assertEquals(7 + records.size * 3, result.fileCount)
            assertEquals(result.sizeBytes, archive.length())
            assertTrue(archive.length() > totalImageBytes * 2)
            assertTrue(archive.length() <= StagedFileExport.MAX_STAGE_BYTES)
            assertTrue(cache.list().orEmpty().isEmpty())

            // ZipFile does not itself enforce each member's CRC. Recompute sizes
            // and CRCs for every entry in BOTH containers independently.
            fun verifyCrc(zip: java.util.zip.ZipFile) {
                val names = mutableSetOf<String>()
                val buffer = ByteArray(8192)
                zip.entries().asSequence().forEach { entry ->
                    assertTrue("Duplicate entry ${entry.name}", names.add(entry.name))
                    val crc = java.util.zip.CRC32()
                    var size = 0L
                    zip.getInputStream(entry).use { input ->
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            crc.update(buffer, 0, count)
                            size += count
                        }
                    }
                    assertEquals("Member size ${entry.name}", entry.size, size)
                    assertEquals("Member CRC ${entry.name}", entry.crc, crc.value)
                }
            }
            fun java.util.zip.ZipFile.bytes(name: String): ByteArray =
                getInputStream(checkNotNull(getEntry(name))).use { it.readBytes() }
            java.util.zip.ZipFile(archive).use { zip ->
                verifyCrc(zip)
                assertEquals(result.fileCount, zip.size())
                assertEquals(ids.size, zip.entries().asSequence().count { it.name.endsWith(".jpg") })
                // Copy nested workbook to disk rather than holding all archive bytes in memory.
                zip.getInputStream(checkNotNull(zip.getEntry("PlateReport/report.xlsx"))).use { input ->
                    workbook.outputStream().use { output -> input.copyTo(output) }
                }
                val csv = zip.bytes("PlateReport/report.csv").toText()
                val json = zip.bytes("PlateReport/report.json").toText()
                assertEquals(records.size + 1, csv.lineSequence().count())
                records.forEachIndexed { index, record ->
                    val prefix = "PlateReport/evidence/record_${(index + 1).toString().padStart(4, '0')}"
                    val frame = images.getValue(ids[index * 2])
                    val crop = images.getValue(ids[index * 2 + 1])
                    assertArrayEquals(frame, zip.bytes("$prefix/best_frame.jpg"))
                    assertArrayEquals(crop, zip.bytes("$prefix/plate_crop.jpg"))
                    val metadata = zip.bytes("$prefix/metadata.json").toText()
                    assertTrue(metadata.contains(record.id.toString()))
                    assertTrue(metadata.contains(record.plateText.orEmpty()))
                    assertTrue(metadata.contains(record.violation.orEmpty()))
                    assertTrue(metadata.contains(record.address.orEmpty()))
                    assertTrue(metadata.contains(pairs.getValue(record.id).bestFrame.toString()))
                    assertTrue(metadata.contains(pairs.getValue(record.id).plateCrop.toString()))
                    assertTrue(csv.contains(record.id.toString()))
                    assertTrue(json.contains(record.id.toString()))
                }
            }
            java.util.zip.ZipFile(workbook).use { zip ->
                verifyCrc(zip)
                assertEquals(ids.size, zip.entries().asSequence().count { it.name.startsWith("xl/media/") })
                val sheet = parseXml(zip.bytes("xl/worksheets/sheet1.xml"))
                val namespace = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                assertEquals(records.size + 1, sheet.getElementsByTagNameNS(namespace, "row").length)
                val cells = sheet.getElementsByTagNameNS(namespace, "c")
                val values = (0 until cells.length).associate { i ->
                    val cell = cells.item(i) as Element
                    cell.getAttribute("r") to cell.textContent
                }
                val drawingNamespace = "http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing"
                val drawings = parseXml(zip.bytes("xl/drawings/drawing1.xml"))
                val anchors = drawings.getElementsByTagNameNS(drawingNamespace, "oneCellAnchor")
                assertEquals(ids.size, anchors.length)
                val relationships = parseXml(zip.bytes("xl/drawings/_rels/drawing1.xml.rels"))
                    .getElementsByTagNameNS("http://schemas.openxmlformats.org/package/2006/relationships", "Relationship")
                val targets = (0 until relationships.length).associate { i ->
                    val relationship = relationships.item(i) as Element
                    relationship.getAttribute("Id") to relationship.getAttribute("Target")
                }
                assertEquals(ids.size, targets.size)
                records.forEachIndexed { index, record ->
                    val row = index + 2
                    val prefix = "evidence/record_${(index + 1).toString().padStart(4, '0')}"
                    assertEquals(record.plateText, values.getValue("A$row"))
                    assertEquals(record.originalOcrText, values.getValue("B$row"))
                    assertEquals(record.plateText, values.getValue("C$row"))
                    assertEquals(record.violation, values.getValue("D$row"))
                    assertEquals(record.address, values.getValue("E$row"))
                    assertEquals(record.status.wireValue, values.getValue("K$row"))
                    assertEquals("$prefix/best_frame.jpg;$prefix/plate_crop.jpg", values.getValue("L$row"))
                    assertEquals(record.id.toString(), values.getValue("M$row"))
                    assertEquals(pairs.getValue(record.id).bestFrame.toString(), values.getValue("T$row"))
                    assertEquals(pairs.getValue(record.id).plateCrop.toString(), values.getValue("U$row"))
                    repeat(2) { role ->
                        val imageIndex = index * 2 + role
                        val imageNumber = imageIndex + 1
                        val anchor = anchors.item(imageIndex) as Element
                        assertEquals((index + 1).toString(), anchor.getElementsByTagNameNS(drawingNamespace, "row").item(0).textContent)
                        assertEquals((13 + role).toString(), anchor.getElementsByTagNameNS(drawingNamespace, "col").item(0).textContent)
                        val blip = anchor.getElementsByTagNameNS("http://schemas.openxmlformats.org/drawingml/2006/main", "blip").item(0) as Element
                        assertEquals("../media/image$imageNumber.jpg", targets.getValue(blip.getAttributeNS(
                            "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")))
                        assertArrayEquals(images.getValue(ids[imageIndex]), zip.bytes("xl/media/image$imageNumber.jpg"))
                    }
                }
                assertEquals(220, ImageIO.read(zip.bytes("xl/media/image${ids.size}.jpg").inputStream()).width)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `streaming standalone workbook handles evidence above aggregate budget`() {
        val records = (1..3).map { record(it).copy(status = RecognitionStatus.HUMAN_CONFIRMED) }
        val pairs = records.associate { it.id to association() }
        val ids = pairs.values.flatMap { listOf(it.bestFrame, it.plateCrop) }
        val imageSize = 1_500_000
        val opens = mutableMapOf<EvidenceImageId, Int>()
        val source = EvidenceImageSource { id ->
            opens[id] = opens.getOrDefault(id, 0) + 1
            val bytes = ByteArray(imageSize) { ids.indexOf(id).toByte() }
            bytes[0] = 0xff.toByte()
            bytes[1] = 0xd8.toByte()
            bytes[imageSize - 2] = 0xff.toByte()
            bytes[imageSize - 1] = 0xd9.toByte()
            ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(bytes))
        }
        val output = ByteArrayOutputStream()
        val target = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                assertEquals(ids.associateWith { 1 }, opens)
                return output
            }
        }
        val result = ZipExporter(target, source, pairs)
            .exportWorkbookStreaming(ExportSession(ProjectId.newId(), records))
        assertEquals(output.size().toLong(), result)
        assertEquals(ids.associateWith { 2 }, opens)
        assertTrue(imageSize * ids.size > ZipExportLimits.MAX_TOTAL_IMAGE_BYTES)
        val workbook = unzip(output.toByteArray())
        parseXml(workbook.getValue("xl/worksheets/sheet1.xml"))
        ids.indices.forEach { index ->
            val image = workbook.getValue("xl/media/image${index + 1}.jpg")
            assertEquals(imageSize, image.size)
            assertEquals(index.toByte(), image[2])
        }
    }

    @Test
    fun `large staged reviewed workbook preserves every row history and JPEG pair`() {
        val records = (1..128).map { record(it).copy(status = RecognitionStatus.HUMAN_CONFIRMED) }
        val longHistory = "مشاهده🚘\r\n".repeat(7_001)
        val longDecisions = "ادغام و بازگشت | ".repeat(4_000)
        val pairs = records.mapIndexed { index, record ->
            record.id to association().copy(
                observationTimes = if (index == 0) longHistory else "observation-$index",
                duplicateDecisions = if (index == 0) longDecisions else "decision-$index",
            )
        }.toMap()
        val ids = records.flatMap { with(pairs.getValue(it.id)) { listOf(bestFrame, plateCrop) } }
        // Real, deterministic JPEGs; unlike JPEG-marker-only fixtures, an actual
        // spreadsheet reader can decode these. Every image has a different seed.
        val images = ids.mapIndexed { index, id ->
            val random = java.util.Random(index.toLong())
            val bitmap = BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until bitmap.width) for (y in 0 until bitmap.height) {
                bitmap.setRGB(x, y, random.nextInt())
            }
            id to ByteArrayOutputStream().also {
                check(ImageIO.write(bitmap, "jpg", it))
            }.toByteArray()
        }.toMap()
        assertTrue(images.values.sumOf { it.size } > ZipExportLimits.MAX_TOTAL_IMAGE_BYTES)
        val root = java.nio.file.Files.createTempDirectory("lpi-large-reviewed-xlsx-").toFile()
        try {
            val cache = File(root, "cache").apply { check(mkdir()) }
            val workbook = File(root, "reviewed.xlsx")
            var destinationOpened = false
            val opens = mutableMapOf<EvidenceImageId, Int>()
            val source = EvidenceImageSource { id ->
                opens[id] = opens.getOrDefault(id, 0) + 1
                ExportEvidenceImage(EvidenceImageFormat.JPEG, images.getValue(id).inputStream())
            }
            val bytes = StagedFileExport.write(cache, destination = {
                assertFalse(destinationOpened)
                destinationOpened = true
                assertEquals(ids.associateWith { 2 }, opens)
                workbook.outputStream()
            }, verifyZip = true) { openStage ->
                val target = object : ZipDestination {
                    override fun openOutputStream() = openStage()
                }
                ZipExporter(target, source, pairs).exportWorkbookStreaming(ExportSession(ProjectId.newId(), records))
            }
            assertTrue(destinationOpened)
            assertEquals(bytes, workbook.length())
            assertTrue(bytes > ZipExportLimits.MAX_TOTAL_IMAGE_BYTES)
            assertTrue(bytes < StagedFileExport.MAX_STAGE_BYTES)
            assertTrue(cache.list().orEmpty().isEmpty())
            java.util.zip.ZipFile(workbook).use { zip ->
                fun entry(name: String) = zip.getInputStream(checkNotNull(zip.getEntry(name))).use { it.readBytes() }
                val sheet = parseXml(entry("xl/worksheets/sheet1.xml"))
                val rows = sheet.getElementsByTagNameNS("http://schemas.openxmlformats.org/spreadsheetml/2006/main", "row")
                assertEquals(records.size + 1, rows.length)
                val cells = sheet.getElementsByTagNameNS("http://schemas.openxmlformats.org/spreadsheetml/2006/main", "c")
                val values = (0 until cells.length).associate { i ->
                    val cell = cells.item(i) as Element
                    assertTrue(cell.textContent.length <= 32767)
                    cell.getAttribute("r") to cell.textContent
                }
                assertEquals(longDecisions, values.getValue("AA2") + values.getValue("AC2") + values.getValue("AD2"))
                assertEquals(longHistory, values.getValue("AB2") + values.getValue("AE2") + values.getValue("AF2"))
                val lastRow = records.size + 1
                assertEquals("observation-127", values.getValue("AB$lastRow"))
                assertEquals("decision-127", values.getValue("AA$lastRow"))
                records.forEachIndexed { index, record ->
                    val row = index + 2
                    assertEquals(record.plateText, values.getValue("A$row"))
                    assertEquals(record.id.toString(), values.getValue("M$row"))
                    assertEquals(record.status.wireValue, values.getValue("K$row"))
                    val frame = index * 2 + 1
                    val crop = frame + 1
                    assertEquals("xl/media/image$frame.jpg;xl/media/image$crop.jpg", values.getValue("L$row"))
                    assertArrayEquals(images.getValue(ids[frame - 1]), entry("xl/media/image$frame.jpg"))
                    assertArrayEquals(images.getValue(ids[crop - 1]), entry("xl/media/image$crop.jpg"))
                }
                val drawings = parseXml(entry("xl/drawings/drawing1.xml"))
                val drawingNamespace = "http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing"
                val anchors = drawings.getElementsByTagNameNS(drawingNamespace, "oneCellAnchor")
                assertEquals(ids.size, anchors.length)
                (0 until anchors.length).forEach { index ->
                    val anchor = anchors.item(index) as Element
                    assertEquals((index / 2 + 1).toString(), anchor.getElementsByTagNameNS(drawingNamespace, "row").item(0).textContent)
                    assertEquals((13 + index % 2).toString(), anchor.getElementsByTagNameNS(drawingNamespace, "col").item(0).textContent)
                }
                assertEquals(ids.size, zip.entries().asSequence().count { it.name.startsWith("xl/media/") })
                assertEquals(320, ImageIO.read(entry("xl/media/image${ids.size}.jpg").inputStream()).width)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `oversized fixed XLSX cell is rejected before output is opened`() {
        val approved = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED, address = "x".repeat(32768))
        val pair = association()
        val target = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream = error("Invalid workbook opened destination")
        }
        val exporter = ZipExporter(target, source(mapOf(pair.bestFrame to jpeg(Color.RED), pair.plateCrop to jpeg(Color.BLUE))),
            mapOf(approved.id to pair))
        val session = ExportSession(ProjectId.newId(), listOf(approved))
        assertThrows(IllegalArgumentException::class.java) { exporter.exportWorkbookStreaming(session) }
        assertThrows(IllegalArgumentException::class.java) { exporter.exportStreaming(session) }
    }

    @Test
    fun `streaming standalone workbook rejects pending and missing evidence before destination`() {
        val pending = record(1)
        val approved = pending.copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val pair = association()
        var opened = false
        val target = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(target).exportWorkbookStreaming(ExportSession(ProjectId.newId(), emptyList()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(target).exportWorkbookStreaming(ExportSession(ProjectId.newId(), listOf(pending)))
        }
        assertThrows(IllegalStateException::class.java) {
            ZipExporter(target, source(mapOf(pair.bestFrame to jpeg(Color.RED))), mapOf(approved.id to pair))
                .exportWorkbookStreaming(ExportSession(ProjectId.newId(), listOf(approved)))
        }
        assertFalse(opened)
    }

    @Test
    fun `streaming validates explicit reviewed selection and all evidence before destination`() {
        val pending = record(1)
        val approved = pending.copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val ids = association()
        var opened = false
        val target = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(target).exportStreaming(ExportSession(ProjectId.newId(), emptyList()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ZipExporter(target, null, mapOf(pending.id to ids))
                .exportStreaming(ExportSession(ProjectId.newId(), listOf(pending)))
        }
        assertThrows(IllegalStateException::class.java) {
            ZipExporter(target, source(mapOf(ids.bestFrame to jpeg(Color.RED), ids.plateCrop to byteArrayOf(1))),
                mapOf(approved.id to ids))
                .exportStreaming(ExportSession(ProjectId.newId(), listOf(approved)))
        }
        assertFalse(opened)
    }

    @Test
    fun `cancellation during evidence read closes image and never opens destination`() {
        val record = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val pair = association()
        var cancelled = false
        var closed = false
        var opened = false
        val output = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        val evidence = EvidenceImageSource {
            val stream = object : java.io.InputStream() {
                override fun read(): Int {
                    cancelled = true
                    return 1
                }
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (cancelled) error("Read after cancellation")
                    buffer[offset] = 1
                    cancelled = true
                    return 1
                }
                override fun close() { closed = true }
            }
            ExportEvidenceImage(EvidenceImageFormat.JPEG, stream)
        }
        val exporter = ZipExporter(output, evidence, mapOf(record.id to pair), checkCancelled = {
            if (cancelled) throw java.util.concurrent.CancellationException()
        })
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            exporter.exportStreaming(ExportSession(ProjectId.newId(), listOf(record)))
        }
        assertTrue(closed)
        assertFalse(opened)
    }

    @Test
    fun `standalone CSV retains aggregate preflight limit without opening destination`() {
        val records = (1..3).map { record(it).copy(status = RecognitionStatus.HUMAN_CONFIRMED) }
        val pairs = records.associate { it.id to association() }
        val image = ByteArray(ZipExportLimits.MAX_IMAGE_BYTES).apply {
            this[0] = 0xff.toByte()
            this[1] = 0xd8.toByte()
            this[size - 2] = 0xff.toByte()
            this[size - 1] = 0xd9.toByte()
        }
        var opened = false
        val output = object : ZipDestination {
            override fun openOutputStream(): ByteArrayOutputStream {
                opened = true
                return ByteArrayOutputStream()
            }
        }
        val exporter = ZipExporter(output, EvidenceImageSource {
            ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(image))
        }, pairs)
        assertThrows(IllegalStateException::class.java) {
            exporter.exportCsv(ExportSession(ProjectId.newId(), records))
        }
        assertFalse(opened)
    }

    @Test
    fun `streaming archive reports a failed destination write`() {
        val approved = record(1).copy(status = RecognitionStatus.HUMAN_CONFIRMED)
        val ids = association()
        val target = object : ZipDestination {
            override fun openOutputStream() = object : java.io.OutputStream() {
                private var written = 0
                override fun write(value: Int) {
                    if (++written > 128) throw IOException("Synthetic destination failure")
                }
            }
        }
        assertThrows(IOException::class.java) {
            ZipExporter(target, source(mapOf(ids.bestFrame to jpeg(Color.RED), ids.plateCrop to jpeg(Color.BLUE))),
                mapOf(approved.id to ids))
                .exportStreaming(ExportSession(ProjectId.newId(), listOf(approved)))
        }
    }

    private fun association() = ZipEvidenceAssociation(
        EvidenceImageId(UUID.randomUUID()), EvidenceImageId(UUID.randomUUID()),
    )

    private fun jpeg(color: Color): ByteArray {
        val image = BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 4) for (y in 0 until 4) image.setRGB(x, y, color.rgb)
        val output = ByteArrayOutputStream()
        check(ImageIO.write(image, "jpg", output))
        return output.toByteArray()
    }

    private fun source(images: Map<EvidenceImageId, ByteArray>) = EvidenceImageSource { id ->
        images[id]?.let { ExportEvidenceImage(EvidenceImageFormat.JPEG, ByteArrayInputStream(it)) }
    }

    private fun destination(output: ByteArrayOutputStream) = object : ZipDestination {
        override fun openOutputStream() = output
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes), StandardCharsets.UTF_8).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
            }
        }
        return entries
    }

    private fun parseXml(bytes: ByteArray) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun ByteArray.toText() = toString(StandardCharsets.UTF_8)
}
