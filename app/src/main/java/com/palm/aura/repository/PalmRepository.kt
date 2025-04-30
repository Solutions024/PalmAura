package com.palm.aura.repository

import androidx.annotation.WorkerThread
import com.palm.aura.data.Palm
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for managing the current palm biometric data.
 * Maintains a single source of truth for the application.
 *
 * This is thread-safe and follows the single responsibility principle.
 */
@Singleton
class PalmRepository @Inject constructor() {

    // Thread-safe holder for the current palm
    private val currentPalm = AtomicReference<Palm?>(null)

    /**
     * Sets the current palm (overwriting any existing value)
     */
    @WorkerThread
    fun setPalm(palm: Palm) {
        currentPalm.set(palm)
    }

    /**
     * Gets the current palm or null if none exists
     */
    @WorkerThread
    fun getPalm(): Palm? = currentPalm.get()

    /**
     * Clears the current palm data
     */
    @WorkerThread
    fun clearPalm() {
        currentPalm.set(null)
    }

    /**
     * Updates the current palm if it matches the expected value (thread-safe compare-and-set)
     */
    @WorkerThread
    fun updatePalmIf(expected: Palm?, newValue: Palm?): Boolean {
        return currentPalm.compareAndSet(expected, newValue)
    }

    /**
     * Gets the current palm and clears it in one atomic operation
     */
    @WorkerThread
    fun getAndClearPalm(): Palm? = currentPalm.getAndSet(null)

    /**
     * Checks if there is a palm currently stored
     */
    fun hasPalm(): Boolean = currentPalm.get() != null
}
