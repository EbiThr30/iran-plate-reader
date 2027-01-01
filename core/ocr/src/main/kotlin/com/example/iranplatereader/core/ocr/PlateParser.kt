package com.example.iranplatereader.core.ocr

import com.example.iranplatereader.core.model.OcrResult

enum class PlateType { PASSENGER, MOTORCYCLE, OTHER }

enum class PlateValidation { VALID, INVALID, AMBIGUOUS }

/** Slots describe visual reading order, not a claim that a format is officially approved. */
sealed class PlateSlot {
    data class Digits(val count: Int) : PlateSlot() {
        init {
            require(count > 0) { "Digit count must be positive" }
        }
    }

    class Letter(allowed: Set<Char>) : PlateSlot() {
        private val letters: Set<Char> = allowed.toSet()

        init {
            require(letters.isNotEmpty() && letters.all {
                normalizeCharacter(it) == it && (it in 'A'..'Z' || it in '\u0600'..'\u06FF') &&
                    Character.isLetter(it)
            }) { "Letters must be nonempty and already normalized" }
        }

        internal fun accepts(character: Char): Boolean = character in letters
    }
}

class PlateGrammar(val type: PlateType, slots: List<PlateSlot>) {
    val slots: List<PlateSlot> = slots.toList()

    init {
        require(this.slots.isNotEmpty()) { "A grammar needs at least one slot" }
    }
}

/**
 * The passenger example is 2 digits / letter / 3 digits / 2 digits in visual order.
 * Its letter list and format are draft examples, not authoritative or approved. MOTORCYCLE
 * and OTHER are intentionally not inferred: supply their grammars explicitly. Latin letters
 * are not transliterated to Persian letters.
 */
object DraftPlateGrammars {
    fun defaults(): List<PlateGrammar> = listOf(
        PlateGrammar(
            PlateType.PASSENGER,
            listOf(
                PlateSlot.Digits(2),
                PlateSlot.Letter("ابپتثجچدذرزسشصضطظعغفقکگلمنوهی".toSet()),
                PlateSlot.Digits(3),
                PlateSlot.Digits(2),
            ),
        ),
    )
}

/** The supplied text is preserved verbatim; normalizedText is diagnostic even when invalid. */
class ParsedPlateCandidate internal constructor(
    val rawText: String,
    val normalizedText: String,
    val matchingTypes: List<PlateType>,
) {
    val validation: PlateValidation = when (matchingTypes.size) {
        0 -> PlateValidation.INVALID
        1 -> PlateValidation.VALID
        else -> PlateValidation.AMBIGUOUS
    }

    override fun toString(): String =
        "ParsedPlateCandidate(text=<redacted>, matchingTypes=$matchingTypes, validation=$validation)"
}

/**
 * Confidence belongs to the original OCR result, not to the parser or each alternative.
 * A syntactic match is not recognition, approval, or a calibrated confidence estimate.
 * [hasDisagreement] compares all normalized candidates, even invalid ones. An invalid
 * primary keeps the overall INVALID status despite disagreement or valid alternatives.
 */
class PlateParseResult internal constructor(
    val primary: ParsedPlateCandidate,
    val alternatives: List<ParsedPlateCandidate>,
    val confidence: Float,
    val validation: PlateValidation,
    val hasDisagreement: Boolean,
) {
    val type: PlateType? =
        if (validation == PlateValidation.VALID) primary.matchingTypes.single() else null

    // No threshold or automatic-confirmation policy has been approved.
    val needsReview: Boolean = true

    override fun toString(): String =
        "PlateParseResult(text=<redacted>, confidence=$confidence, validation=$validation, " +
            "type=$type, hasDisagreement=$hasDisagreement)"
}

fun interface PlateParser {
    fun parse(result: OcrResult): PlateParseResult
}

/**
 * Parses [OcrResult.rawText] and its explicitly supplied alternatives in their original order;
 * the upstream normalizedText is not treated as an additional observation. Never substitutes
 * a valid alternative for an invalid primary or guesses visually confusable characters. ASCII
 * spaces and at most one hyphen per separator are accepted only between grammar slots; other
 * characters remain invalid. Only digit-script, Arabic kaf/yeh and Latin case variants are
 * normalized; Arabic alif maqsura and visually similar OCR characters are not substituted.
 */
class ConfigurablePlateParser(
    grammars: List<PlateGrammar> = DraftPlateGrammars.defaults(),
) : PlateParser {
    private val grammars = grammars.map { PlateGrammar(it.type, it.slots) }

    override fun parse(result: OcrResult): PlateParseResult {
        val primary = parseCandidate(result.rawText)
        val alternatives = result.alternatives.map(::parseCandidate)
        val hasDisagreement = alternatives.any { it.normalizedText != primary.normalizedText }
        val validation = when {
            primary.validation == PlateValidation.INVALID -> PlateValidation.INVALID
            primary.validation == PlateValidation.AMBIGUOUS ||
                alternatives.any { it.validation == PlateValidation.AMBIGUOUS } ||
                hasDisagreement -> PlateValidation.AMBIGUOUS
            else -> PlateValidation.VALID
        }
        return PlateParseResult(primary, alternatives, result.confidence, validation, hasDisagreement)
    }

    private fun parseCandidate(raw: String): ParsedPlateCandidate {
        val input = normalize(raw)
        val types = grammars.filter { it.matches(input) }.map { it.type }.distinct()
        return ParsedPlateCandidate(raw, input.text, types)
    }
}

private data class NormalizedInput(
    val text: String,
    val separatorPositions: Set<Int>,
    val invalidSeparators: Boolean,
) {
    override fun toString(): String = "NormalizedInput(text=<redacted>)"
}

private fun normalize(raw: String): NormalizedInput {
    val text = StringBuilder()
    val positions = mutableSetOf<Int>()
    val trimmed = raw.trim(' ')
    var hyphensInSeparator = 0
    var repeatedHyphen = false
    for (character in trimmed) {
        if (character == ' ' || character == '-') {
            positions.add(text.length)
            if (character == '-' && ++hyphensInSeparator > 1) repeatedHyphen = true
        } else {
            text.append(normalizeCharacter(character))
            hyphensInSeparator = 0
        }
    }
    return NormalizedInput(
        text.toString(),
        positions,
        repeatedHyphen || 0 in positions || text.length in positions,
    )
}

private fun normalizeCharacter(character: Char): Char = when (character) {
    in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
    in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
    '\u0643' -> '\u06A9'
    '\u064A' -> '\u06CC'
    in 'a'..'z' -> character.uppercaseChar()
    else -> character
}

private fun PlateGrammar.matches(input: NormalizedInput): Boolean {
    if (input.invalidSeparators) return false
    var offset = 0
    val boundaries = mutableSetOf<Int>()
    for (slot in slots) {
        when (slot) {
            is PlateSlot.Digits -> {
                if (slot.count > input.text.length - offset) return false
                if (!(offset until offset + slot.count).all { input.text[it] in '0'..'9' }) {
                    return false
                }
                offset += slot.count
            }
            is PlateSlot.Letter -> {
                if (offset >= input.text.length || !slot.accepts(input.text[offset])) return false
                offset++
            }
        }
        boundaries.add(offset)
    }
    return offset == input.text.length && input.separatorPositions.all { it in boundaries }
}
