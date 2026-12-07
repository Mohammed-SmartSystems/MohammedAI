package com.mohammedai.lens.search

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mohammedai.lens.core.AppPreferences
import com.mohammedai.lens.core.NetworkMonitor
import com.mohammedai.lens.search.model.SearchResponseState
import com.mohammedai.lens.search.model.SearchSourceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

/**
 * Real web search & reference engine.
 * Tries secure Backend Search endpoint first; if backend is unreachable, falls back
 * honestly to Wikipedia public REST API when online. Never fabricates links.
 */
class WebSearchEngine(
    private val client: OkHttpClient,
    private val preferences: AppPreferences,
    private val networkMonitor: NetworkMonitor,
    private val sourceRanker: SourceRanker
) {
    private val gson = Gson()

    suspend fun search(query: String, language: String = "ar"): SearchResponseState =
        withContext(Dispatchers.IO) {
            if (!networkMonitor.isOnline()) {
                return@withContext SearchResponseState(
                    items = emptyList(),
                    provider = "offline",
                    isOffline = true,
                    errorMessage = "لا يوجد اتصال بالإنترنت"
                )
            }

            if (query.isBlank()) {
                return@withContext SearchResponseState(emptyList(), "none", isOffline = false)
            }

            // 1. Try Backend Search
            try {
                val payload = JsonObject().apply {
                    addProperty("query", query)
                    addProperty("language", language)
                }
                val request = Request.Builder()
                    .url("${preferences.backendUrl}/api/v1/search")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val root = gson.fromJson(resp.body?.string().orEmpty(), JsonObject::class.java)
                        val arr = root.getAsJsonArray("results")
                        val items = arr?.mapNotNull { el ->
                            val o = el.asJsonObject
                            val url = o.get("url")?.asString ?: return@mapNotNull null
                            SearchSourceItem(
                                title = o.get("title")?.asString ?: url,
                                url = url,
                                snippet = o.get("snippet")?.asString.orEmpty(),
                                domain = o.get("source")?.asString ?: ""
                            )
                        }.orEmpty()
                        return@withContext SearchResponseState(
                            items = sourceRanker.rank(items),
                            provider = root.get("provider")?.asString ?: "backend",
                            isOffline = false
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall through to Wikipedia public API
            }

            // 2. Public Wikipedia API Fallback (Real results, no API key required)
            return@withContext searchWikipediaPublic(query, language)
        }

    private fun searchWikipediaPublic(query: String, language: String): SearchResponseState {
        return try {
            val lang = if (language == "ar") "ar" else "en"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&srlimit=5"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MohammedAiSmartLens/1.0")
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return SearchResponseState(emptyList(), "wikipedia", false, "HTTP ${resp.code}")
                }
                val root = gson.fromJson(resp.body?.string().orEmpty(), JsonObject::class.java)
                val searchArr = root.getAsJsonObject("query")?.getAsJsonArray("search")
                val items = searchArr?.mapNotNull { el ->
                    val o = el.asJsonObject
                    val title = o.get("title")?.asString ?: return@mapNotNull null
                    val snippet = o.get("snippet")?.asString.orEmpty().replace(Regex("<[^>]+>"), "")
                    val pageUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(' ', '_'), "UTF-8")}"
                    SearchSourceItem(
                        title = title,
                        url = pageUrl,
                        snippet = snippet,
                        domain = "$lang.wikipedia.org"
                    )
                }.orEmpty()

                SearchResponseState(
                    items = sourceRanker.rank(items),
                    provider = "wikipedia_public",
                    isOffline = false
                )
            }
        } catch (e: Exception) {
            SearchResponseState(emptyList(), "error", false, e.message)
        }
    }
}
