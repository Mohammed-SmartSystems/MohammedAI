package com.mohammedai.lens.search

import com.mohammedai.lens.search.model.SearchSourceItem

/**
 * Ranks web search references by domain credibility and relevance.
 */
class SourceRanker {
    private val trustedDomains = setOf(
        "wikipedia.org", "ar.wikipedia.org", "en.wikipedia.org",
        "britannica.com", "nih.gov", "who.int", "ieee.org",
        "developer.android.com", "github.com", "stackoverflow.com",
        "nature.com", "sciencedirect.com", "nasa.gov"
    )

    fun rank(items: List<SearchSourceItem>): List<SearchSourceItem> {
        return items.map { item ->
            val cleanDomain = item.domain.lowercase().removePrefix("www.")
            val bonus = when {
                trustedDomains.any { cleanDomain.endsWith(it) } -> 35
                cleanDomain.endsWith(".edu") || cleanDomain.endsWith(".gov") || cleanDomain.endsWith(".org") -> 25
                item.url.startsWith("https://") -> 10
                else -> 0
            }
            item.copy(credibilityScore = (50 + bonus).coerceAtMost(100))
        }.sortedByDescending { it.credibilityScore }
    }
}
