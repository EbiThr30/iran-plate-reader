package com.example.iranplatereader.core.ocr

import com.example.iranplatereader.core.model.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateParserTest {
    private val parser = ConfigurablePlateParser()

    @Test
    fun `passenger normalizes mixed digits and arabic letter forms while retaining raw`() {
        val raw = " ۱۲-ك-٣۴۵-۶٧ "
        val result = parser.parse(ocr(raw, normalized = "must not be used"))

        assertEquals(raw, result.primary.rawText)
        assertEquals("12ک34567", result.primary.normalizedText)
        assertEquals(PlateType.PASSENGER, result.type)
        assertEquals(PlateValidation.VALID, result.validation)
        assertEquals(0.73f, result.confidence, 0f)
        assertTrue(result.needsReview)
        for (letter in listOf('ي', 'ی')) {
            assertEquals("12ی34567", parser.parse(ocr("12${letter}34567")).primary.normalizedText)
            assertEquals(PlateValidation.VALID, parser.parse(ocr("12${letter}34567")).validation)
        }
    }

    @Test
    fun `motorcycle is opt in and never guessed from a missing passenger letter`() {
        val motorcycle = PlateGrammar(
            PlateType.MOTORCYCLE,
            listOf(PlateSlot.Digits(3), PlateSlot.Digits(5)),
        )
        val configured = ConfigurablePlateParser(DraftPlateGrammars.defaults() + motorcycle)
        listOf("۱۲۳ ٤٥۶۷٨", "12345678", "12 5 345 67").forEach {
            assertEquals(PlateValidation.INVALID, parser.parse(ocr(it)).validation)
            assertNull(parser.parse(ocr(it)).type)
        }
        val result = configured.parse(ocr("۱۲۳ ٤٥۶۷٨"))
        assertEquals("12345678", result.primary.normalizedText)
        assertEquals(PlateType.MOTORCYCLE, result.type)
        assertEquals(PlateValidation.VALID, result.validation)
        assertEquals(PlateValidation.INVALID, configured.parse(ocr("1234567")).validation)
        assertEquals(PlateValidation.INVALID, configured.parse(ocr("123456789")).validation)
        assertEquals(PlateValidation.INVALID, configured.parse(ocr("12 5 345 67")).validation)
    }

    @Test
    fun `other is not guessed but accepts an explicit separate grammar`() {
        val other = PlateGrammar(
            PlateType.OTHER,
            listOf(PlateSlot.Letter(setOf('D')), PlateSlot.Digits(4)),
        )
        val configured = ConfigurablePlateParser(DraftPlateGrammars.defaults() + other)
        assertEquals(PlateValidation.INVALID, parser.parse(ocr("d-۱۲۳۴")).validation)
        val result = configured.parse(ocr("d-۱۲۳۴"))
        assertEquals("D1234", result.primary.normalizedText)
        assertEquals(PlateType.OTHER, result.type)
        assertEquals(PlateValidation.VALID, result.validation)
    }

    @Test
    fun `invalid and visually ambiguous characters are not silently repaired`() {
        listOf(
            "", "  ", "12ب3456", "12ب345678", "1Oب34567", "12B34567",
            "12ب34O67", "12ب34567!", "12ب34567\u200f", "12ب34567\n999",
            "12ب٣٤٥۶۷۸", "12ب34567/9", "12ى34567", "12ب٣٤٥۶۷\u200d",
            "12ب۳۴۵۶۷\u0301", "12ب३४५६७", "12ب34567\n", "\t12ب34567",
        ).forEach { raw ->
            val result = parser.parse(ocr(raw))
            assertEquals(PlateValidation.INVALID, result.validation)
            assertNull(result.type)
            assertEquals(raw, result.primary.rawText)
            assertTrue(result.needsReview)
        }
    }

    @Test
    fun `government alef and temporary gaf plates are valid`() {
        for (letter in listOf('ا', 'گ')) {
            val result = parser.parse(ocr("12${letter}34567"))
            assertEquals(PlateValidation.VALID, result.validation)
            assertEquals(PlateType.PASSENGER, result.type)
            assertTrue(result.needsReview)
        }
    }

    @Test
    fun `separators are accepted only at slot boundaries`() {
        listOf("1-2ب34567", "12ب34-567", "-12ب34567", "12ب34567-",
            "12_ب34567", "12 345678", "12--ب34567", "12- -ب34567",
            "12\nب34567", "12\tب34567", "12\u00a0ب34567").forEach {
            assertEquals(PlateValidation.INVALID, parser.parse(ocr(it)).validation)
        }
        assertEquals(PlateValidation.VALID, parser.parse(ocr("12 - ب - 345 - 67")).validation)
    }

    @Test
    fun `explicit alternatives retain order raw text and expose conflict`() {
        val result = parser.parse(ocr("12ب34567", listOf("۱۲ ب ۳۴۵ ۶۷", "12پ34567", "unreadable")))
        assertEquals(listOf("۱۲ ب ۳۴۵ ۶۷", "12پ34567", "unreadable"),
            result.alternatives.map { it.rawText })
        assertEquals(listOf(PlateValidation.VALID, PlateValidation.VALID, PlateValidation.INVALID),
            result.alternatives.map { it.validation })
        assertEquals(PlateValidation.AMBIGUOUS, result.validation)
        assertTrue(result.hasDisagreement)
        assertNull(result.type)
        assertTrue(result.needsReview)
    }

    @Test
    fun `equivalent explicit alternatives do not invent disagreement`() {
        val result = parser.parse(ocr("12ك34567", listOf("۱۲ک۳۴۵۶۷", "12 ک 345 67")))
        assertEquals(PlateValidation.VALID, result.validation)
        assertEquals(PlateType.PASSENGER, result.type)
        assertFalse(result.hasDisagreement)
        assertTrue(result.needsReview)
    }

    @Test
    fun `different invalid alternative is disagreement not a valid single reading`() {
        val result = parser.parse(ocr("12ب34567", listOf("12ب34O67")))
        assertEquals(PlateValidation.VALID, result.primary.validation)
        assertEquals(PlateValidation.INVALID, result.alternatives.single().validation)
        assertEquals("12ب34O67", result.alternatives.single().rawText)
        assertEquals("12ب34O67", result.alternatives.single().normalizedText)
        assertTrue(result.hasDisagreement)
        assertEquals(PlateValidation.AMBIGUOUS, result.validation)
        assertNull(result.type)
    }

    @Test
    fun `valid alternative never replaces an invalid primary and disagreement stays visible`() {
        val result = parser.parse(ocr("12B34567", listOf("12ب34567", "invalid")))
        assertEquals(PlateValidation.INVALID, result.validation)
        assertEquals("12B34567", result.primary.rawText)
        assertEquals(PlateValidation.INVALID, result.primary.validation)
        assertEquals(PlateValidation.VALID, result.alternatives.first().validation)
        assertEquals(PlateValidation.INVALID, result.alternatives.last().validation)
        assertTrue(result.hasDisagreement)
        assertNull(result.type)
    }

    @Test
    fun `invalid primary with identical invalid alternative does not invent disagreement`() {
        val result = parser.parse(ocr("12B34567", listOf("۱۲b۳۴۵۶۷")))
        assertEquals(PlateValidation.INVALID, result.validation)
        assertEquals(PlateValidation.INVALID, result.alternatives.single().validation)
        assertFalse(result.hasDisagreement)
    }

    @Test
    fun `overlapping types remain ambiguous and duplicate same type does not`() {
        val digits = listOf(PlateSlot.Digits(3), PlateSlot.Digits(5))
        val motorcycle = PlateGrammar(PlateType.MOTORCYCLE, digits)
        val other = PlateGrammar(PlateType.OTHER, digits)
        val ambiguous = ConfigurablePlateParser(listOf(motorcycle, other)).parse(ocr("12345678"))
        assertEquals(listOf(PlateType.MOTORCYCLE, PlateType.OTHER), ambiguous.primary.matchingTypes)
        assertEquals(PlateValidation.AMBIGUOUS, ambiguous.validation)
        assertNull(ambiguous.type)
        val duplicate = ConfigurablePlateParser(listOf(motorcycle, motorcycle)).parse(ocr("12345678"))
        assertEquals(PlateValidation.VALID, duplicate.validation)
        assertEquals(PlateType.MOTORCYCLE, duplicate.type)
    }

    @Test
    fun `ambiguous alternative is reported even when primary is unambiguous`() {
        val motorcycle = PlateGrammar(PlateType.MOTORCYCLE, listOf(PlateSlot.Digits(8)))
        val other = PlateGrammar(PlateType.OTHER, listOf(PlateSlot.Digits(8)))
        val configured = ConfigurablePlateParser(DraftPlateGrammars.defaults() + motorcycle + other)
        val result = configured.parse(ocr("12ب34567", listOf("12345678")))
        assertEquals(PlateValidation.VALID, result.primary.validation)
        assertEquals(PlateValidation.AMBIGUOUS, result.alternatives.single().validation)
        assertEquals(PlateValidation.AMBIGUOUS, result.validation)
        assertNull(result.type)
        assertTrue(result.hasDisagreement)
    }

    @Test
    fun `configuration is validated and caller collection mutations do not alter parser`() {
        assertThrows(IllegalArgumentException::class.java) { PlateSlot.Digits(0) }
        assertThrows(IllegalArgumentException::class.java) { PlateSlot.Letter(emptySet()) }
        assertThrows(IllegalArgumentException::class.java) { PlateSlot.Letter(setOf('ك')) }
        assertThrows(IllegalArgumentException::class.java) { PlateGrammar(PlateType.OTHER, emptyList()) }
        val letters = mutableSetOf('D')
        val slots = mutableListOf<PlateSlot>(PlateSlot.Letter(letters), PlateSlot.Digits(4))
        val grammars = mutableListOf(PlateGrammar(PlateType.OTHER, slots))
        val configured = ConfigurablePlateParser(grammars)
        letters.clear()
        slots.clear()
        grammars.clear()
        assertEquals(PlateValidation.VALID, configured.parse(ocr("D1234")).validation)
        assertEquals(PlateValidation.INVALID, ConfigurablePlateParser(emptyList()).parse(ocr("D1234")).validation)
    }

    @Test
    fun `diagnostic string representations do not disclose primary or alternatives`() {
        val result = parser.parse(ocr("12ب34567", listOf("12پ34567")))
        for (text in listOf(result.toString(), result.primary.toString(), result.alternatives.single().toString())) {
            assertFalse(text.contains("12ب34567"))
            assertFalse(text.contains("12پ34567"))
        }
    }

    @Test
    fun `internal normalization diagnostics never expose plate text`() {
        val constructor = Class.forName(
            "com.example.iranplatereader.core.ocr.NormalizedInput",
        ).getDeclaredConstructor(String::class.java, Set::class.java, Boolean::class.javaPrimitiveType)
        constructor.isAccessible = true
        val input = constructor.newInstance("12ب34567", emptySet<Int>(), false)
        assertFalse(input.toString().contains("12ب34567"))
    }

    private fun ocr(
        raw: String,
        alternatives: List<String> = emptyList(),
        normalized: String? = null,
    ) = OcrResult(raw, normalized, alternatives, 0.73f)
}
