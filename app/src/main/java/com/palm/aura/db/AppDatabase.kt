package com.palm.aura.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.palm.aura.data.TransactionDetailsDao
import com.palm.aura.data.TransactionDetailsEntity

@Database(
    entities = [TransactionDetailsEntity::class],
    version = 1
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDetailsDao(): TransactionDetailsDao
}
