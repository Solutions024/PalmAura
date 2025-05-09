package com.palm.aura.repository

import androidx.annotation.WorkerThread
import com.palm.aura.data.User
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for managing the current user data.
 * Provides thread-safe access and mutation.
 */
@Singleton
class UserRepository @Inject constructor() {

    // Thread-safe holder for the current user
    private val currentUser = AtomicReference<User?>(null)

    /**
     * Sets the current user (overwriting any existing value)
     */
    @WorkerThread
    fun setUser(user: User) {
        currentUser.set(user)
    }

    /**
     * Gets the current user or null if none exists
     */
    @WorkerThread
    fun getUser(): User? = currentUser.get()

    /**
     * Clears the current user data
     */
    @WorkerThread
    fun clearUser() {
        currentUser.set(null)
    }

    /**
     * Atomically updates the user if it matches the expected value
     */
    @WorkerThread
    fun updateUserIf(expected: User?, newValue: User?): Boolean {
        return currentUser.compareAndSet(expected, newValue)
    }

    /**
     * Atomically retrieves and clears the current user
     */
    @WorkerThread
    fun getAndClearUser(): User? = currentUser.getAndSet(null)

    /**
     * Checks if a user is currently stored
     */
    fun hasUser(): Boolean = currentUser.get() != null
}
