package com.danielsalas.reflectorai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IndexedItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<IndexedItem>)

    @Query("DELETE FROM indexed_items WHERE sourceType = :sourceType")
    suspend fun deleteBySourceType(sourceType: String)

    @Query("DELETE FROM indexed_items")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM indexed_items")
    fun observeCount(): Flow<Int>
}
