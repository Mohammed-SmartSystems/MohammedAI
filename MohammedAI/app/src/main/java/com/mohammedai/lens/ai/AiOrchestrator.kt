package com.mohammedai.lens.ai

import android.graphics.Bitmap
import android.util.Base64
import com.mohammedai.lens.ai.model.AiProvider
import com.mohammedai.lens.ai.model.VisionAnalysisResult
import com.mohammedai.lens.core.NetworkMonitor
import com.mohammedai.lens.ocr.EntityExtractor
import com.mohammedai.lens.ocr.OcrEngine
import com.mohammedai.lens.vision.ObjectDetectionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Coordinates on-device OCR, local ML Kit object labeling, entity extraction,
 * and cloud Vision AI analysis. Never fabricates cloud results when offline or unconfigured.
 */
class AiOrchestrator(
    private val ocrEngine: OcrEngine,
    private val entityExtractor: EntityExtractor,
    private val objectDetectionEngine: ObjectDetectionEngine,
    private val backendAiProvider: AiProvider,
    private val networkMonitor: NetworkMonitor
) {

    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        userPrompt: String? = null,
        language: String = "ar"
    ): VisionAnalysisResult = coroutineScope {
        val ocrDeferred = async { ocrEngine.recognizeText(bitmap) }
        val localVisionDeferred = async { objectDetectionEngine.analyze(bitmap) }

        val ocr = ocrDeferred.await()
        val localVision = localVisionDeferred.await()
        val entities = entityExtractor.extract(ocr.fullText)

        if (!networkMonitor.isOnline()) {
            return@coroutineScope buildLocalOnlyResult(
                ocrText = ocr.fullText,
                localLabels = localVision.labels,
                urls = entities.urls,
                dates = entities.dates,
                keywords = entities.keywords,
                notice = if (language == "ar") {
                    "لا يوجد اتصال بالإنترنت: تم عرض التحليل المحلي (OCR والتعرف على العناصر) فقط."
                } else {
                    "Offline: Showing local OCR & object recognition only."
                }
            )
        }

        val jpegBase64 = encodeScaledJpeg(bitmap)
        val cloudResult = backendAiProvider.analyzeFrame(
            imageBase64 = jpegBase64,
            ocrText = ocr.fullText,
            localLabels = localVision.labels,
            userPrompt = userPrompt,
            language = language
        )

        cloudResult.fold(
            onSuccess = { cloud ->
                val mergedObjects = (cloud.objects + localVision.labels).distinct()
                val queries = cloud.searchQueries.ifEmpty {
                    (entities.keywords.take(2) + localVision.labels.take(2)).distinct()
                }
                VisionAnalysisResult(
                    title = cloud.title.ifBlank { localVision.labels.firstOrNull() ?: "تحليل اللقطة" },
                    summary = cloud.summary,
                    category = cloud.category,
                    objects = mergedObjects,
                    explanation = cloud.explanation,
                    translation = cloud.translation,
                    searchQueries = queries,
                    ocrText = ocr.fullText,
                    urls = entities.urls,
                    dates = entities.dates,
                    keywords = entities.keywords,
                    isCloudBacked = true,
                    statusNotice = null
                )
            },
            onFailure = { err ->
                buildLocalOnlyResult(
                    ocrText = ocr.fullText,
                    localLabels = localVision.labels,
                    urls = entities.urls,
                    dates = entities.dates,
                    keywords = entities.keywords,
                    notice = if (language == "ar") {
                        "خدمة الرؤية السحابية غير مهيأة أو غير متصلة (${err.message?.take(60)}). تم عرض التحليل المحلي."
                    } else {
                        "Cloud Vision unavailable (${err.message?.take(60)}). Showing local analysis."
                    }
                )
            }
        )
    }

    private fun buildLocalOnlyResult(
        ocrText: String,
        localLabels: List<String>,
        urls: List<String>,
        dates: List<String>,
        keywords: List<String>,
        notice: String
    ): VisionAnalysisResult {
        val labelSummary = if (localLabels.isNotEmpty()) {
            "العناصر المكتشفة محليًا: ${localLabels.joinToString("، ")}"
        } else {
            "تم فحص الإطار محليًا."
        }
        val textPreview = if (ocrText.isNotBlank()) {
            "تم استخراج ${ocrText.lines().size} سطرًا من النص."
        } else {
            "لم يتم رصد نصوص لاتينية واضحة محليًا."
        }
        return VisionAnalysisResult(
            title = localLabels.firstOrNull() ?: "تحليل محلي للّقطة",
            summary = "$labelSummary\n$textPreview",
            category = "local_analysis",
            objects = localLabels,
            explanation = "لتفعيل الشرح العميق والترجمة الفورية، تأكد من تشغيل خادم Backend وتزويده بمفتاح GEMINI_API_KEY.",
            translation = "",
            searchQueries = (keywords.take(2) + localLabels.take(2)).distinct(),
            ocrText = ocrText,
            urls = urls,
            dates = dates,
            keywords = keywords,
            isCloudBacked = false,
            statusNotice = notice
        )
    }

    private suspend fun encodeScaledJpeg(bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        val maxDim = 1280
        val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height))
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val stream = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        if (target !== bitmap) target.recycle()
        Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
