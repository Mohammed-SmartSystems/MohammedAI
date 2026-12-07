package com.mohammedai.lens.ai

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mohammedai.lens.ai.model.AiProvider
import com.mohammedai.lens.ai.model.CloudVisionPayload
import com.mohammedai.lens.core.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Connects to the secure backend proxy so no secret API keys are embedded inside the APK.
 */
class BackendAiProvider(
    private val client: OkHttpClient,
    private val preferences: AppPreferences
) : AiProvider {

    override val providerName: String = "SecureBackendVision"
    private val gson = Gson()

    override suspend fun analyzeFrame(
        imageBase64: String,
        ocrText: String,
        localLabels: List<String>,
        userPrompt: String?,
        language: String
    ): Result<CloudVisionPayload> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = preferences.backendUrl
            val payload = JsonObject().apply {
                addProperty("imageBase64", imageBase64)
                addProperty("ocrText", ocrText)
                addProperty("language", language)
                addProperty("mode", "auto")
                if (!userPrompt.isNullOrBlank()) {
                    addProperty("userPrompt", userPrompt)
                }
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("$baseUrl/api/v1/vision/analyze")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Backend HTTP ${response.code}: $raw")
                    )
                }
                val root = gson.fromJson(raw, JsonObject::class.java)
                val resultObj = root.getAsJsonObject("result")
                    ?: return@withContext Result.failure(IllegalStateException("Missing result JSON"))
                val parsed = gson.fromJson(resultObj, CloudVisionPayload::class.java)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
