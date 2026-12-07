package com.mohammedai.lens.search.model

data class SearchSourceItem(
    val title: String,
    val url: String,
    val snippet: String,
    val domain: String,
    val credibilityScore: Int = 50
)

data class SearchResponseState(
    val items: List<SearchSourceItem>,
    val provider: String,
    val isOffline: Boolean,
    val errorMessage: String? = null
)
