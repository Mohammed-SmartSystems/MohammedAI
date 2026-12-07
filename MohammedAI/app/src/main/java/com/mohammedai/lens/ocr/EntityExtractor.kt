package com.mohammedai.lens.ocr

import java.util.regex.Pattern

data class ExtractedEntities(
    val urls: List<String>,
    val emails: List<String>,
    val dates: List<String>,
    val keywords: List<String>
)

/**
 * Extracts URLs, emails, dates, and salient keywords from OCR + AI text.
 */
class EntityExtractor {

    fun extract(text: String): ExtractedEntities {
        if (text.isBlank()) {
            return ExtractedEntities(emptyList(), emptyList(), emptyList(), emptyList())
        }

        val urls = findMatches(URL_PATTERN, text)
        val emails = findMatches(EMAIL_PATTERN, text)
        val dates = findMatches(DATE_PATTERN, text)

        val stopWords = setOf(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "have",
            "من", "في", "على", "إلى", "عن", "مع", "هذا", "هذه", "التي", "الذي", "كان", "أن"
        )

        val keywords = text
            .replace(Regex("""https?://\S+"""), " ")
            .split(Regex("""[\s,.;:!?()\[\]"'،؛]+"""))
            .map { it.trim() }
            .filter { it.length >= 3 && it.lowercase() !in stopWords }
            .distinct()
            .take(8)

        return ExtractedEntities(
            urls = urls,
            emails = emails,
            dates = dates,
            keywords = keywords
        )
    }

    private fun findMatches(pattern: Pattern, text: String): List<String> {
        val matcher = pattern.matcher(text)
        val results = LinkedHashSet<String>()
        while (matcher.find()) {
            matcher.group()?.trim()?.let { if (it.isNotEmpty()) results.add(it) }
        }
        return results.toList()
    }

    companion object {
        private val URL_PATTERN = Pattern.compile(
            """(https?://[\w\-._~:/?#\[\]@!$&'()*+,;=%]+)""",
            Pattern.CASE_INSENSITIVE
        )
        private val EMAIL_PATTERN = Pattern.compile(
            """[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}"""
        )
        private val DATE_PATTERN = Pattern.compile(
            """\b(\d{1,4}[-/]\d{1,2}[-/]\d{1,4})\b"""
        )
    }
}
