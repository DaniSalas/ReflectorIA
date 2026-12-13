package com.danielsalas.reflectorai.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "indexed_items",
    indices = [Index(value = ["sourceKey"], unique = true), Index(value = ["sourceType"])]
)
data class IndexedItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceKey: String,
    val sourceType: String,
    val title: String,
    val content: String,
    val capturedAt: Long? = null
)
