package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ClientAnalysisDao {
    @Query("SELECT * FROM client_analysis ORDER BY timestamp DESC")
    fun getAllAnalysis(): Flow<List<ClientAnalysis>>

    @Query("SELECT * FROM client_analysis WHERE id = :id LIMIT 1")
    suspend fun getAnalysisById(id: Long): ClientAnalysis?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: ClientAnalysis): Long

    @Update
    suspend fun updateAnalysis(analysis: ClientAnalysis)

    @Delete
    suspend fun deleteAnalysis(analysis: ClientAnalysis)
}
