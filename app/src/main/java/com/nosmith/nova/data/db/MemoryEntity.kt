package com.nosmith.nova.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memories",
    indices = [Index(value = ["subject"])]
)
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val subject: String,
    val subjectDisplay: String,
    val content: String,
    val fullStatement: String,
    val keywords: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val category: String = "PERSONAL",
    val isArchived: Boolean = false
)
