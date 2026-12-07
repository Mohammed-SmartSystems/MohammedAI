package com.mohammedai.lens.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class OcrResult(
    val fullText: String,
    val lines: List<String>,
    val hasArabicScript: Boolean,
    val hasLatinScript: Boolean
)

/**
 * On-device OCR engine using Google ML Kit.
 * Note: ML Kit's bundled Latin recognizer extracts English/Latin text offline.
 * Arabic script detection is also flagged so Vision AI performs high-accuracy Arabic + bilingual OCR.
 */
class OcrEngine {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeText(bitmap: Bitmap): OcrResult {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = recognizer.process(image).await()
            val text = result.text.trim()
            val lines = result.textBlocks.flatMap { block ->
                block.lines.map { it.text.trim() }
            }.filter { it.isNotEmpty() }

            OcrResult(
                fullText = text,
                lines = lines,
                hasArabicScript = containsArabic(text),
                hasLatinScript = text.any { it in 'A'..'Z' || it in 'a'..'z' }
            )
        } catch (_: Exception) {
            OcrResult(
                fullText = "",
                lines = emptyList(),
                hasArabicScript = false,
                hasLatinScript = false
            )
        }
    }

    private fun containsArabic(text: String): Boolean {
        return text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' }
    }
}
