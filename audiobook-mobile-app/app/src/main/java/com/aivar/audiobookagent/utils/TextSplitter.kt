package com.aivar.audiobookagent.utils

enum class ChunkMode { SENTENCE, PARAGRAPH }

object TextSplitter {

    // U+0000 null -- never in novel text, not in [.!?], so sentence regex treats it as sentence body.
    private const val ABBR_PLACEHOLDER = '\u0000'

    // Common abbreviations whose trailing period must not trigger a sentence split.
    private val ABBREV_REGEX = Regex(
        """\\b(Mr|Mrs|Ms|Dr|Prof|Sr|Jr|Rev|Gov|Sgt|Cpl|Pvt|Lt|Gen|Capt|Col|Maj|St|Mt|Ft|vs|etc|al|pp|no|vol|ch|fig|dept|est|approx)\\.""",
        RegexOption.IGNORE_CASE
    )

    private fun protectAbbreviations(text: String): String =
        ABBREV_REGEX.replace(text) { it.value.dropLast(1) + ABBR_PLACEHOLDER }

    private fun restoreAbbreviations(text: String): String =
        text.replace(ABBR_PLACEHOLDER, '.')

    fun stripDoubleQuotes(text: String): String {
        return text
            .replace("\u0022".toRegex(), "")
            .replace("\u201C".toRegex(), "")
            .replace("\u201D".toRegex(), "")
            .replace("\u201E".toRegex(), "")
            .replace("\u201F".toRegex(), "")
    }

    fun sanitizeForTTS(text: String): String {
        return text
            .replace('\u2018', '\'') // left single quotation mark
            .replace('\u2019', '\'') // right single / apostrophe
            .replace('\u201A', '\'') // single low-9 quotation mark
            .replace('\u201B', '\'') // single high-reversed-9 quotation mark
            .replace('\u2013', ',') // en-dash -> pause
            .replace('\u2014', ',') // em-dash -> pause
            .replace('\u2026', '.') // ellipsis -> period
            .replace('\u00A0', ' ') // non-breaking space
            .trim()
    }

    fun splitIntoSentences(text: String): List<String> {
        val cleaned = text.replace(Regex("""\r\n|\r"""), "\n")
        if (cleaned.isBlank()) return emptyList()
        val protected = protectAbbreviations(cleaned)
        val sentenceRegex = Regex("""[^.!?]+(?:[.!?]+['\u00BB]?|\n\n|$)""")
        return sentenceRegex.findAll(protected)
            .map { restoreAbbreviations(it.value).trim() }
            .filter { it.isNotBlank() }
            .toList()
            .ifEmpty { listOf(cleaned.trim()) }
    }

    fun splitIntoParagraphs(text: String): List<String> {
        return text.split(Regex("""\n\s*\n"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    fun splitText(text: String, mode: ChunkMode): List<String> {
        return when (mode) {
            ChunkMode.SENTENCE -> splitIntoSentences(text)
            ChunkMode.PARAGRAPH -> splitIntoParagraphs(text)
        }
    }

    /**
     * Splits text into paragraphs, each further split into sentences.
     * flatten() of result matches splitText() exactly so highlight indices align.
     */
    fun splitTextByParagraphs(text: String, mode: ChunkMode): List<List<String>> {
        val paragraphs = splitIntoParagraphs(text)
        return paragraphs.map { paragraph ->
            when (mode) {
                ChunkMode.SENTENCE -> splitIntoSentences(paragraph).ifEmpty { listOf(paragraph) }
                ChunkMode.PARAGRAPH -> listOf(paragraph)
            }
        }
    }
}
