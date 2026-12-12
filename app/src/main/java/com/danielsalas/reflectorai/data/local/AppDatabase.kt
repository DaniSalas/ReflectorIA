package com.danielsalas.reflectorai.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [CreatureDNA::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun creatureDao(): CreatureDao
}
