package com.palm.aura.db

import androidx.room.TypeConverter
import com.palm.aura.data.TransactionStatus
import com.palm.aura.data.TransactionType
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class Converters {

    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    @TypeConverter
    fun fromTimestamp(value: String?): LocalDateTime? = value?.let {
        LocalDateTime.parse(it, formatter)
    }

    @TypeConverter
    fun dateToTimestamp(date: LocalDateTime?): String? = date?.format(formatter)

    @TypeConverter
    fun fromTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun toTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun fromTransactionStatus(value: String): TransactionStatus = TransactionStatus.valueOf(value)

    @TypeConverter
    fun toTransactionStatus(status: TransactionStatus): String = status.name
}
