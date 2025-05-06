package com.palm.aura.utils

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.palm.aura.data.TransactionType
import com.palm.aura.encryption.SecretManager
import com.palm.aura.encryption.SecretProvider
import com.palm.aura.encryption.TimeSource
import java.text.SimpleDateFormat
import java.util.*

@SuppressLint("SimpleDateFormat")
fun generateOrderId(transactionType: TransactionType): String {
    // Prefix based on transaction type
    val prefix = when (transactionType) {
        TransactionType.REGISTRATION -> "AURA_REG_"
        TransactionType.PAYMENT -> "AURA_PAY_"
    }

    // Get current timestamp in a short format (yyyyMMddHHmmss)
    val timestamp = SimpleDateFormat("yyyyMMddHHmmss").format(Date())

    // Generate a random 3-character alphanumeric suffix
    val randomSuffix = UUID.randomUUID().toString().take(3).uppercase(Locale.ROOT)

    // Concatenate to form the order ID and ensure it does not exceed 15 characters
    val orderId = "$prefix$timestamp$randomSuffix"

    // Ensure the final order ID length is within the 15 character limit
    return orderId.take(15)
}

fun secureWipe(array: CharArray) {
    array.fill('\u0000')
}

fun secureWipe(builder: StringBuilder) {
    for (i in builder.indices) {
        builder.setCharAt(i, '\u0000')
    }
    builder.clear()
}

@SuppressLint("HardwareIds")
fun getAndroidId(context: Context): String {
    return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
}



