package com.danielsalas.reflectorai.data.local

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context

@Database(
    entities = [CreatureDNA::class, ConversationMessage::class, IndexedItem::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun creatureDao(): CreatureDao
    abstract fun conversationDao(): ConversationDao
    abstract fun indexedItemDao(): IndexedItemDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `conversation_messages` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `role` TEXT NOT NULL, " +
                        "`content` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `indexed_items` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sourceKey` TEXT NOT NULL, " +
                        "`sourceType` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, " +
                        "`capturedAt` INTEGER)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_indexed_items_sourceKey` " +
                        "ON `indexed_items` (`sourceKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_indexed_items_sourceType` " +
                        "ON `indexed_items` (`sourceType`)"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reflector_ai_db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
