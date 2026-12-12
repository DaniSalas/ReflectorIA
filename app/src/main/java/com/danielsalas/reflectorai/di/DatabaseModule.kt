package com.danielsalas.reflectorai.di

import android.content.Context
import androidx.room.Room
import com.danielsalas.reflectorai.data.local.AppDatabase
import com.danielsalas.reflectorai.data.local.CreatureDao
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
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "reflector_ai_db"
        ).build()
    }

    @Provides
    fun provideCreatureDao(appDatabase: AppDatabase): CreatureDao {
        return appDatabase.creatureDao()
    }
}
