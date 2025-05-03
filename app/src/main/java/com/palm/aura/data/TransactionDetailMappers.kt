package com.palm.aura.data

fun TransactionDetails.toEntity(): TransactionDetailsEntity {
    return TransactionDetailsEntity(
        transactionId = this.transactionId,
        timestamp = this.timestamp,
        walletNumber = this.walletNumber,
        amount = this.amount,
        currency = this.currency,
        description = this.description,
        referenceNumber = this.referenceNumber,
        transactionType = this.transactionType,
        transactionStatus = this.transactionStatus,
        orderId = this.orderId
    )
}

fun TransactionDetailsEntity.toDomain(): TransactionDetails {
    return TransactionDetails(
        transactionId = this.transactionId,
        timestamp = this.timestamp,
        walletNumber = this.walletNumber,
        amount = this.amount,
        currency = this.currency,
        description = this.description,
        referenceNumber = this.referenceNumber,
        transactionType = this.transactionType,
        transactionStatus = this.transactionStatus,
        orderId = this.orderId
    )
}
