package com.palm.aura.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity(tableName = "transaction_details")
data class TransactionDetailsEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val transactionId: String?,
    val timestamp: LocalDateTime,
    val amount: String,
    val currency: String,
    val walletNumber: String?,
    val description: String?,
    val referenceNumber: String?,
    val transactionType: TransactionType,
    val transactionStatus: TransactionStatus,
    val orderId: String?
)
