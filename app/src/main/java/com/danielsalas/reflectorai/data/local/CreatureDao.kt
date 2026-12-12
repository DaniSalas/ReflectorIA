package com.danielsalas.reflectorai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CreatureDao {
    @Query("SELECT * FROM creature_dna WHERE id = 1")
    fun getDna(): Flow<CreatureDNA?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateDna(dna: CreatureDNA)
}
