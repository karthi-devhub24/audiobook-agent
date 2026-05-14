package com.aivar.audiobookagent.utils

enum class ChunkMode { SENTENCE, PARAGRAPH }

object TextSplitter {

    // Remove all double-quote variants from stored/display text.
    // Applied at import time AND at render time so existing chapters are also clean.
    // Raw string regex with actual Unicode chars (U+0022, U+201C, U+201D, U+201E, U+201F)
    // so the character class is immune to file encoding corruption.
    fun stripDoubleQuotes(text: String): String {
        return text.replace(Regex("""["“”„‟]"""), "")
    }

    // Sanitize text for speech only — converts smart punctuation to TTS-friendly equivalents.
    // Does NOT affect sentence splitting (called per-sentence after splitting).
    fun sanitizeForTTS(text: String): String {
        return text
            .replace('‘', ''')  // left single quotation mark → ASCII '
            .replace('’', ''')  // right single quotation mark / apostrophe → ASCII '
            .replace('‚', ''')  // single low-9 quotation mark
            .replace('‛', ''')  // single high-reversed-9 quotation mark
            .replace('–', ',')        // en-dash → pause
            .replace('—', ',')        // em-dash → pause
            .replace('…', '.')        // ellipsis → period (natural pause)
            .replace(' ', ' ')        // non-breaking space → regular space
            .trim()
    }

    fun splitIntoSentences(text: String): List<String> {
        // Split on the text as-is (no sanitization here) so that display indices
        // and TTS indices stay in sync — sanitization is applied per-sentence at speak time.
        val cleaned = text.replace(Regex("""\r\n|\r"""), "\n")
        if (cleaned.isBlank()) return emptyList()

        val sentenceRegex = Regex("""[^.!?]+(?:[.!?]+['»]?|\n\n|$)""")
        return sentenceRegex.findAll(cleaned)
            .map { it.value.trim() }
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
     * Outer list = paragraphs, inner list = sentences within paragraph.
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
