package com.mohammedai.lens.core

import android.content.Context
import com.mohammedai.lens.ai.AiOrchestrator
import com.mohammedai.lens.ai.BackendAiProvider
import com.mohammedai.lens.data.HistoryRepository
import com.mohammedai.lens.data.ImageStorageManager
import com.mohammedai.lens.data.local.LensDatabase
import com.mohammedai.lens.ocr.EntityExtractor
import com.mohammedai.lens.ocr.OcrEngine
import com.mohammedai.lens.search.SourceRanker
import com.mohammedai.lens.search.WebSearchEngine
import com.mohammedai.lens.vision.ObjectDetectionEngine
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val preferences = AppPreferences(appContext)
    val networkMonitor = NetworkMonitor(appContext)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    val ocrEngine = OcrEngine()
    val entityExtractor = EntityExtractor()
    val objectDetectionEngine = ObjectDetectionEngine()
    val backendAiProvider = BackendAiProvider(okHttpClient, preferences)
    val aiOrchestrator = AiOrchestrator(
        ocrEngine = ocrEngine,
        entityExtractor = entityExtractor,
        objectDetectionEngine = objectDetectionEngine,
        backendAiProvider = backendAiProvider,
        networkMonitor = networkMonitor
    )

    val sourceRanker = SourceRanker()
    val webSearchEngine = WebSearchEngine(okHttpClient, preferences, networkMonitor, sourceRanker)

    val imageStorageManager = ImageStorageManager(appContext)
    private val database = LensDatabase.getInstance(appContext)
    val historyRepository = HistoryRepository(database.lensResultDao(), imageStorageManager)
}
