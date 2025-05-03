package com.palm.aura.data

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class TransactionType {
    REGISTRATION,
    PAYMENT
}

enum class TransactionStatus {
    SUCCESS,
    FAILURE,
    UNDEFINED
}

data class TransactionDetails(
    var transactionId: String? = null,
    var timestamp: LocalDateTime,
    var amount: String,
    var currency: String,
    var walletNumber: String? = null,
    var description: String? = null,
    var referenceNumber: String? = null,
    var transactionType: TransactionType,
    var transactionStatus: TransactionStatus = TransactionStatus.UNDEFINED,
    var orderId: String? = null
) {
    private fun getAmountAsBigDecimal(): BigDecimal = try {
        BigDecimal(amount)
    } catch (e: NumberFormatException) {
        BigDecimal.ZERO
    }

    fun getFormattedTimestamp(
        pattern: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, h:mm a")
    ): String {
        val now = LocalDateTime.now()
        return when {
            timestamp.toLocalDate() == now.toLocalDate() ->
                "Today at " + timestamp.format(DateTimeFormatter.ofPattern("h:mm a"))

            timestamp.toLocalDate() == now.minusDays(1).toLocalDate() ->
                "Yesterday at " + timestamp.format(DateTimeFormatter.ofPattern("h:mm a"))

            timestamp.year == now.year ->
                timestamp.format(DateTimeFormatter.ofPattern("MMM dd, h:mm a"))

            else ->
                timestamp.format(DateTimeFormatter.ofPattern("MMM dd, yyyy, h:mm a"))
        }
    }

    fun getFormattedAmount(): String {
        return "$currency $amount"
    }

    fun updateAmount(newAmount: String) {
        require(newAmount.isNotBlank()) { "Amount must not be blank" }
        amount = newAmount
    }

    override fun toString(): String {
        return "TransactionDetails(transactionId='$transactionId', timestamp=$timestamp, currency=$currency, " +
                "type=$transactionType, status=$transactionStatus, orderId=${orderId ?: "null"}, " +
                "description=${description?.let { "***" }}, referenceNumber=${referenceNumber?.let { "***" }})"
    }

    companion object {
        private val TRANSACTION_ID_PATTERN = Regex("^TXN_[0-9a-f]{12}$")

        fun create(
            amount: String,
            currency: String,
            walletNumber: String? = null,
            transactionType: TransactionType,
            transactionStatus: TransactionStatus = TransactionStatus.UNDEFINED,
            orderId: String? = null,
            description: String? = null,
            referenceNumber: String? = null,
            transactionId: String? = null,
            timestamp: LocalDateTime = LocalDateTime.now()
        ): TransactionDetails {
            require(amount.isNotBlank()) { "Amount must not be blank" }

            description?.let {
                require(it.isNotBlank()) { "Description cannot be blank" }
                require(it.length <= 500) { "Description is too long" }
            }

            referenceNumber?.let {
                require(it.isNotBlank()) { "Reference number cannot be blank" }
                require(it.length <= 50) { "Reference number is too long" }
            }

            val formattedAmount = NumberFormat.getNumberInstance().apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }.format(BigDecimal(amount))

            return TransactionDetails(
                transactionId = transactionId,
                timestamp = timestamp,
                walletNumber = walletNumber,
                amount = formattedAmount,
                currency = currency,
                description = description,
                referenceNumber = referenceNumber,
                transactionType = transactionType,
                transactionStatus = transactionStatus,
                orderId = orderId
            )
        }
    }
}
