package com.mohammedai.lens.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lens_results")
data class LensResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val summary: String,
    val explanation: String,
    val translation: String,
    val ocrText: String,
    val sourcesText: String,
    val imagePath: String,
    val createdAtMillis: Long
)
