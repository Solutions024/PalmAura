package com.palm.aura.di

import com.palm.aura.data.TransactionDetailsDao
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    fun provideTransactionDetailsHistoryRepository(
        dao: TransactionDetailsDao
    ): TransactionDetailsHistoryRepository {
        return TransactionDetailsHistoryRepository(dao)
    }
}
