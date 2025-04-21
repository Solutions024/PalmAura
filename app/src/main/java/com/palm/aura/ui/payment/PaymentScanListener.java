package com.palm.aura.ui.payment;

import java.math.BigDecimal;

/**
 * Interface for communication with parent fragment/activity
 */
public interface PaymentScanListener {
    void onScanCancelled();
    void onPaymentProcessed(BigDecimal amount, String transactionId);
}
