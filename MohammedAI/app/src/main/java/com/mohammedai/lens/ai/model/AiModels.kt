package com.mohammedai.lens.ai.model

data class VisionAnalysisResult(
    val title: String,
    val summary: String,
    val category: String,
    val objects: List<String>,
    val explanation: String,
    val translation: String,
    val searchQueries: List<String>,
    val ocrText: String,
    val urls: List<String>,
    val dates: List<String>,
    val keywords: List<String>,
    val isCloudBacked: Boolean,
    val statusNotice: String? = null
)

interface AiProvider {
    val providerName: String
    suspend fun analyzeFrame(
        imageBase64: String,
        ocrText: String,
        localLabels: List<String>,
        userPrompt: String?,
        language: String
    ): Result<CloudVisionPayload>
}

data class CloudVisionPayload(
    val title: String = "",
    val summary: String = "",
    val category: String = "scene",
    val objects: List<String> = emptyList(),
    val explanation: String = "",
    val translation: String = "",
    val searchQueries: List<String> = emptyList()
)
