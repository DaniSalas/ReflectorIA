package com.danielsalas.reflectorai.di

import android.content.Context
import com.danielsalas.reflectorai.data.local.AppDatabase
import com.danielsalas.reflectorai.data.local.CreatureDao
import com.danielsalas.reflectorai.data.local.ConversationDao
import com.danielsalas.reflectorai.data.local.IndexedItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    fun provideCreatureDao(appDatabase: AppDatabase): CreatureDao {
        return appDatabase.creatureDao()
    }

    @Provides
    fun provideConversationDao(appDatabase: AppDatabase): ConversationDao {
        return appDatabase.conversationDao()
    }

    @Provides
    fun provideIndexedItemDao(appDatabase: AppDatabase): IndexedItemDao {
        return appDatabase.indexedItemDao()
    }
}
