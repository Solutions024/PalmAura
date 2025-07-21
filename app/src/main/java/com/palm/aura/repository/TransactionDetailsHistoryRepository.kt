package com.palm.aura.repository

import com.palm.aura.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TransactionDetailsHistoryRepository(
    private val dao: TransactionDetailsDao,
) {
    companion object {
        private const val MAX_HISTORY_SIZE = 20
    }

    suspend fun addToHistory(transaction: TransactionDetailsEntity) = withContext(Dispatchers.IO) {
        dao.insert(transaction)
        maintainHistoryLimit()
    }

    suspend fun getAllHistory(): List<TransactionDetailsEntity> = withContext(Dispatchers.IO) {
        dao.getAll()
    }

    suspend fun getNewestHistory(limit: Int): List<TransactionDetailsEntity> = withContext(Dispatchers.IO) {
        dao.getNewest(limit)
    }

    suspend fun findByType(type: TransactionType): List<TransactionDetailsEntity> = withContext(Dispatchers.IO) {
        dao.findByType(type)
    }

    suspend fun findByOrderId(orderId: String): List<TransactionDetailsEntity> = withContext(Dispatchers.IO) {
        dao.findByOrderId(orderId)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clear()
    }

    suspend fun getTodaysPaymentCount() = withContext(Dispatchers.IO){
        dao.getTodaysPaymentCount()
    }

    suspend fun getTodaysRegistrationCount() = withContext(Dispatchers.IO){
        dao.getTodaysRegistrationCount()
    }

    // Helper method to ensure we only keep MAX_HISTORY_SIZE records
    private suspend fun maintainHistoryLimit() {
        val currentCount = dao.getCount()
        if (currentCount > MAX_HISTORY_SIZE) {
            val excessCount = currentCount - MAX_HISTORY_SIZE
            dao.deleteOldest(excessCount)
        }
    }
}