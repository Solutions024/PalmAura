package com.palm.aura.repository

import androidx.annotation.WorkerThread
import com.palm.aura.data.Merchant
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for managing the current Merchant data.
 * Provides a single source of truth, thread‑safe via AtomicReference.
 */
@Singleton
class MerchantRepository @Inject constructor() {

    // Thread‑safe holder for the current Merchant
    private val currentMerchant = AtomicReference<Merchant?>(null)

    /** Overwrite any existing Merchant. */
    @WorkerThread
    fun setMerchant(merchant: Merchant) {
        currentMerchant.set(merchant)
    }

    /** Retrieve the current Merchant, or null if none set. */
    @WorkerThread
    fun getMerchant(): Merchant? = currentMerchant.get()

    /** Atomically clear the stored Merchant. */
    @WorkerThread
    fun clearMerchant() {
        currentMerchant.set(null)
    }

    /**
     * Atomically update only if the current value equals [expected].
     * @return true if successful, false otherwise.
     */
    @WorkerThread
    fun updateMerchantIf(expected: Merchant?, newValue: Merchant?): Boolean {
        return currentMerchant.compareAndSet(expected, newValue)
    }

    /** Atomically get the current Merchant and then clear it. */
    @WorkerThread
    fun getAndClearMerchant(): Merchant? = currentMerchant.getAndSet(null)

    /** Check whether a Merchant is currently stored. */
    fun hasMerchant(): Boolean = currentMerchant.get() != null
}
