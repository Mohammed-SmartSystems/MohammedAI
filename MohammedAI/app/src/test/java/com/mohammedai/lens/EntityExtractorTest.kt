package com.mohammedai.lens

import com.mohammedai.lens.ocr.EntityExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntityExtractorTest {

    private val extractor = EntityExtractor()

    @Test
    fun extractsUrlsEmailsDatesAndKeywords() {
        val sample = "Visit https://developer.android.com/guide on 2026-12-07 or contact team@mohammedai.app for Smart Lens."
        val result = extractor.extract(sample)

        assertEquals(listOf("https://developer.android.com/guide"), result.urls)
        assertEquals(listOf("team@mohammedai.app"), result.emails)
        assertEquals(listOf("2026-12-07"), result.dates)
        assertTrue(result.keywords.contains("Smart"))
    }
}
