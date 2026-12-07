package com.mohammedai.lens.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LensResultDao {
    @Query("SELECT * FROM lens_results ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<LensResultEntity>>

    @Query("SELECT * FROM lens_results WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LensResultEntity?

    @Insert
    suspend fun insert(item: LensResultEntity): Long

    @Delete
    suspend fun delete(item: LensResultEntity)

    @Query("DELETE FROM lens_results WHERE id = :id")
    suspend fun deleteById(id: Long)
}
