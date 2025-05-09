package com.palm.aura.data

import kotlinx.serialization.Serializable

@Serializable
data class PaymentInfo(
    val orderId: String,
    val paymentReferenceId: String,
    val txnId: String,
    val paymentDateTime: String,
    val statusCode: String,
    val message: String
)

@Serializable
data class PaymentData(
    val paymentInfo: PaymentInfo,
    val status: String,
    val customerName: String,
    val tid: Int,
    val merchant: String,
    val wallet: String? = null
)
