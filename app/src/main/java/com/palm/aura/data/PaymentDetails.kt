package com.palm.aura.data

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*

/**
 * Represents immutable payment transaction details with secure handling of sensitive information.
 */
class PaymentDetails private constructor(
    private val _transactionId: String,
    private val _timestamp: LocalDateTime,
    private val _amount: BigDecimal,
    private val _currency: String, // Changed from Currency to String
    private val _palm: Palm,
    private val _description: String?,
    private val _referenceNumber: String?
) {
    // Public getters for non-sensitive data
    val transactionId: String get() = _transactionId
    val timestamp: LocalDateTime get() = _timestamp
    val description: String? get() = _description
    val referenceNumber: String? get() = _referenceNumber

    // Getter for sensitive data with additional security consideration
    fun getAmount(): BigDecimal = _amount
    fun getCurrency(): String = _currency
    fun getPalm(): Palm = _palm  // Palm class should already handle defensive copying

    companion object {
        private val TRANSACTION_ID_PATTERN = Regex("^TXN_[0-9a-f]{12}$")
        private val DEFAULT_DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME

        /**
         * Creates a new PaymentDetails instance with validation
         */
        @JvmStatic
        fun create(
            amount: BigDecimal,
            currency: String, // Changed from Currency to String
            palm: Palm,
            description: String? = null,
            referenceNumber: String? = null,
            transactionId: String = generateTransactionId(),
            timestamp: LocalDateTime = LocalDateTime.now()
        ): PaymentDetails {
            // Validate inputs
            require(amount > BigDecimal.ZERO) { "Amount must be greater than zero" }
            require(true) { "Palm biometric data is required" }

            if (description != null) {
                require(description.isNotBlank()) { "Description cannot be blank" }
                require(description.length <= 500) { "Description is too long" }
            }

            if (referenceNumber != null) {
                require(referenceNumber.isNotBlank()) { "Reference number cannot be blank" }
                require(referenceNumber.length <= 50) { "Reference number is too long" }
            }

            require(TRANSACTION_ID_PATTERN.matches(transactionId)) {
                "Invalid transaction ID format"
            }

            return PaymentDetails(
                transactionId,
                timestamp,
                amount,
                currency, // Use string currency
                palm,
                description,
                referenceNumber
            )
        }

        /**
         * Creates a PaymentDetails instance with string amount
         */
        @JvmStatic
        fun create(
            amount: String,
            currencyCode: String,
            palm: Palm,
            description: String? = null,
            referenceNumber: String? = null
        ): PaymentDetails {
            try {
                val amountDecimal = BigDecimal(amount)
                return create(
                    amount = amountDecimal,
                    currency = currencyCode, // Use string currency
                    palm = palm,
                    description = description,
                    referenceNumber = referenceNumber
                )
            } catch (e: NumberFormatException) {
                throw IllegalArgumentException("Invalid amount format: $amount", e)
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("Invalid currency code: $currencyCode", e)
            }
        }

        /**
         * Generates a secure transaction ID
         */
        private fun generateTransactionId(): String {
            return "TXN_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12)
        }
    }

    /**
     * Returns the amount formatted according to the currency
     */
    fun getFormattedAmount(): String {
        val locale = Locale.getDefault() // Or use a more specific locale based on the currency
        val currencySymbol = Currency.getInstance(_currency).symbol
        val formatter = NumberFormat.getCurrencyInstance(locale)
        return formatter.format(_amount)
    }

    /**
     * Returns the timestamp formatted according to the specified pattern
     */
    fun getFormattedTimestamp(pattern: DateTimeFormatter = DEFAULT_DATE_FORMAT): String {
        return _timestamp.format(pattern)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PaymentDetails

        if (_transactionId != other._transactionId) return false
        if (_timestamp != other._timestamp) return false
        if (_amount != other._amount) return false
        if (_currency != other._currency) return false
        if (_palm != other._palm) return false
        if (_description != other._description) return false
        if (_referenceNumber != other._referenceNumber) return false

        return true
    }

    override fun hashCode(): Int {
        var result = _transactionId.hashCode()
        result = 31 * result + _timestamp.hashCode()
        result = 31 * result + _amount.hashCode()
        result = 31 * result + _currency.hashCode()
        result = 31 * result + _palm.hashCode()
        result = 31 * result + (_description?.hashCode() ?: 0)
        result = 31 * result + (_referenceNumber?.hashCode() ?: 0)
        return result
    }

    /**
     * Custom toString to prevent sensitive data exposure in logs
     */
    override fun toString(): String {
        return "PaymentDetails(" +
                "transactionId='$_transactionId', " +
                "timestamp=$_timestamp, " +
                "currency=$_currency, " + // Changed to string currency
                "hasPalm=${true}, " +
                "description=${_description?.let { "***" }}, " +
                "referenceNumber=${_referenceNumber?.let { "***" }})"
    }
}
