package com.palm.aura.data

import androidx.room.*

@Dao
interface TransactionDetailsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionDetailsEntity)

    @Query("SELECT * FROM transaction_details ORDER BY timestamp DESC")
    suspend fun getAll(): List<TransactionDetailsEntity>

    @Query("SELECT * FROM transaction_details WHERE transactionType = :type ORDER BY timestamp DESC")
    suspend fun findByType(type: TransactionType): List<TransactionDetailsEntity>

    @Query("SELECT * FROM transaction_details WHERE orderId = :orderId ORDER BY timestamp DESC")
    suspend fun findByOrderId(orderId: String): List<TransactionDetailsEntity>

    @Query("SELECT * FROM transaction_details ORDER BY timestamp ASC LIMIT 1")
    suspend fun getOldest(): TransactionDetailsEntity?

    @Query("SELECT * FROM transaction_details ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getNewest(limit: Int): List<TransactionDetailsEntity>

    @Delete
    suspend fun delete(transaction: TransactionDetailsEntity)

    @Query("DELETE FROM transaction_details")
    suspend fun clear()

    @Query("""
    SELECT COUNT(*) FROM transaction_details 
    WHERE transactionType = 'PAYMENT' 
    AND substr(timestamp, 1, 10) = date('now', 'localtime')
""")
    suspend fun getTodaysPaymentCount(): Int

    @Query("""
    SELECT COUNT(*) FROM transaction_details 
    WHERE transactionType = 'REGISTRATION' 
    AND substr(timestamp, 1, 10) = date('now', 'localtime')
""")
    suspend fun getTodaysRegistrationCount(): Int

    @Query("SELECT COUNT(*) FROM transaction_details")
    suspend fun getCount(): Int

    @Query("""
    DELETE FROM transaction_details
    WHERE id IN (
        SELECT id FROM transaction_details
        ORDER BY timestamp ASC
        LIMIT :count
    )
    """)
    suspend fun deleteOldest(count: Int)
}