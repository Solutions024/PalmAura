package com.palm.aura.repository

import androidx.annotation.WorkerThread
import com.palm.aura.data.TransactionDetails
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for managing the current TransactionDetails.
 * Acts as a single source of truth and is thread-safe.
 */
@Singleton
class TransactionDetailsRepository @Inject constructor() {

    private val currentTransaction = AtomicReference<TransactionDetails?>(null)

    /**
     * Sets the current transaction
     */
    @WorkerThread
    fun setTransaction(transaction: TransactionDetails) {
        currentTransaction.set(transaction)
    }

    /**
     * Returns the current transaction or null if not set
     */
    @WorkerThread
    fun getTransaction(): TransactionDetails? = currentTransaction.get()

    /**
     * Clears the current transaction
     */
    @WorkerThread
    fun clearTransaction() {
        currentTransaction.set(null)
    }

    /**
     * Updates the current transaction only if it matches the expected one
     */
    @WorkerThread
    fun updateTransactionIf(expected: TransactionDetails?, newTransaction: TransactionDetails?): Boolean {
        return currentTransaction.compareAndSet(expected, newTransaction)
    }

    /**
     * Atomically retrieves and clears the current transaction
     */
    @WorkerThread
    fun getAndClearTransaction(): TransactionDetails? = currentTransaction.getAndSet(null)

    /**
     * Checks if a transaction is currently stored
     */
    fun hasTransaction(): Boolean = currentTransaction.get() != null
}
