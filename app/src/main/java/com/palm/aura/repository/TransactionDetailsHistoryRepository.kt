package com.palm.aura.repository

import com.palm.aura.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TransactionDetailsHistoryRepository(
    private val dao: TransactionDetailsDao,
    private val maxHistorySize: Int = 2
) {

    suspend fun addToHistory(transaction: TransactionDetailsEntity) = withContext(Dispatchers.IO) {
        val count = dao.getAll().size
        if (count >= maxHistorySize) {
            val oldest = dao.getOldest()
            if (oldest != null) dao.delete(oldest)
        }
        dao.insert(transaction)
    }

    suspend fun getAllHistory(): List<TransactionDetailsEntity> = withContext(Dispatchers.IO) {
        dao.getAll()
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
}
