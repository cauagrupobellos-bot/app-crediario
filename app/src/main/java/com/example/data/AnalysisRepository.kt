package com.example.data

import kotlinx.coroutines.flow.Flow

class AnalysisRepository(private val clientAnalysisDao: ClientAnalysisDao) {
    val allAnalysis: Flow<List<ClientAnalysis>> = clientAnalysisDao.getAllAnalysis()

    suspend fun getAnalysisById(id: Long): ClientAnalysis? {
        return clientAnalysisDao.getAnalysisById(id)
    }

    suspend fun insert(analysis: ClientAnalysis): Long {
        return clientAnalysisDao.insertAnalysis(analysis)
    }

    suspend fun update(analysis: ClientAnalysis) {
        clientAnalysisDao.updateAnalysis(analysis)
    }

    suspend fun delete(analysis: ClientAnalysis) {
        clientAnalysisDao.deleteAnalysis(analysis)
    }
}
