package com.palm.aura.data

import java.util.UUID

/**
 * Represents a user with biometric palm identification data.
 * Immutable class with secure handling of biometric and user data.
 */
class User private constructor(
    private val _username: String,
    private val _customerId: String,
    private val _leftPalm: Palm,
    private val _rightPalm: Palm
) {
    // Public getters
    val username: String get() = _username
    val customerId: String get() = _customerId

    // Get palms with proper validation
    fun getLeftPalm(): Palm = _leftPalm
    fun getRightPalm(): Palm = _rightPalm

    companion object {
        private val CUSTOMER_ID_PATTERN = Regex("^CUST_ID_[0-9a-f]{8}$")

        /**
         * Creates a User instance with validation
         */
        @JvmStatic
        fun create(
            username: String,
            leftPalm: Palm,
            rightPalm: Palm,
            customerId: String = generateCustomerId()
        ): User {
            // Validate username
            require(username.isNotBlank()) { "Username cannot be blank" }
            require(username.length in 3..50) { "Username must be between 3 and 50 characters" }

            // Validate palms
            require(leftPalm.palmType == Palm.LEFT_PALM) {
                "Left palm must be of type LEFT_PALM"
            }
            require(rightPalm.palmType == Palm.RIGHT_PALM) {
                "Right palm must be of type RIGHT_PALM"
            }

            // Validate customerId format
            require(CUSTOMER_ID_PATTERN.matches(customerId)) {
                "Invalid customer ID format"
            }

            return User(username, customerId, leftPalm, rightPalm)
        }

        /**
         * Generates a secure customer ID
         */
        @JvmStatic
        fun generateCustomerId(): String {
            return "CUST_ID_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as User

        if (_username != other._username) return false
        if (_customerId != other._customerId) return false
        if (_leftPalm != other._leftPalm) return false
        if (_rightPalm != other._rightPalm) return false

        return true
    }

    override fun hashCode(): Int {
        var result = _username.hashCode()
        result = 31 * result + _customerId.hashCode()
        result = 31 * result + _leftPalm.hashCode()
        result = 31 * result + _rightPalm.hashCode()
        return result
    }

    /**
     * Custom toString to prevent sensitive data exposure in logs
     */
    override fun toString(): String {
        return "User(username='$_username', customerId='$_customerId', " +
                "hasLeftPalm=${true}, hasRightPalm=${true})"
    }
}