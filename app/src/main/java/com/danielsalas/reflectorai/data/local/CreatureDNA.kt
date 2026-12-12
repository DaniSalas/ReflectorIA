package com.danielsalas.reflectorai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "creature_dna")
data class CreatureDNA(
    @PrimaryKey val id: Int = 1,
    val name: String = "Reflector",
    val identityPronoun: String = "elle",
    val genderIdentity: String = "no_definido",
    val activationPhrase: String = "Hola Reflector", // Nueva configuración
    val curiosity: Float = 0.5f,
    val energy: Float = 0.5f,
    val empathy: Float = 0.5f,
    val lastUpdated: Long = System.currentTimeMillis()
)
