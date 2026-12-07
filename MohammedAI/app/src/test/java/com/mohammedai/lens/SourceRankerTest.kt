package com.mohammedai.lens

import com.mohammedai.lens.search.SourceRanker
import com.mohammedai.lens.search.model.SearchSourceItem
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceRankerTest {

    private val ranker = SourceRanker()

    @Test
    fun ranksCredibleSourcesHigher() {
        val items = listOf(
            SearchSourceItem("Random Blog", "http://blog.example.com/post", "Snippet", "blog.example.com"),
            SearchSourceItem("Android Docs", "https://developer.android.com/reference", "Official", "developer.android.com")
        )
        val ranked = ranker.rank(items)
        assertEquals("developer.android.com", ranked.first().domain)
    }
}
