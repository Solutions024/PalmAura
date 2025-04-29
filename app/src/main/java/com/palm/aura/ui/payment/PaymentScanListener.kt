package com.palm.aura.ui.payment

import java.math.BigDecimal

/**
 * Interface for communication with parent fragment/activity
 */
interface PaymentScanListener {
    fun onScanCancelled()
    fun onPaymentProcessed(amount: BigDecimal, transactionId: String)
}
