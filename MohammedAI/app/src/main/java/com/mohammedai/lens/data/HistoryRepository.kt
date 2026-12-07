package com.mohammedai.lens.data

import android.graphics.Bitmap
import com.mohammedai.lens.data.local.LensResultDao
import com.mohammedai.lens.data.local.LensResultEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class HistoryRepository(
    private val dao: LensResultDao,
    private val imageStorage: ImageStorageManager
) {
    fun observeHistory(): Flow<List<LensResultEntity>> = dao.observeAll()

    suspend fun getById(id: Long): LensResultEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    suspend fun saveResult(
        bitmap: Bitmap,
        title: String,
        summary: String,
        explanation: String,
        translation: String,
        ocrText: String,
        sourcesText: String
    ): Long = withContext(Dispatchers.IO) {
        val path = imageStorage.saveCapture(bitmap)
        dao.insert(
            LensResultEntity(
                title = title,
                summary = summary,
                explanation = explanation,
                translation = translation,
                ocrText = ocrText,
                sourcesText = sourcesText,
                imagePath = path,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteResult(item: LensResultEntity) = withContext(Dispatchers.IO) {
        imageStorage.deleteCapture(item.imagePath)
        dao.delete(item)
    }
}
