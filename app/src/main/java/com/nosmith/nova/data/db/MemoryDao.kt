package com.nosmith.nova.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE isArchived = 0 ORDER BY updatedAtMillis DESC")
    fun observeActive(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE isArchived = 1 ORDER BY updatedAtMillis DESC")
    fun observeArchived(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE isArchived = 0 ORDER BY updatedAtMillis DESC")
    suspend fun getAll(): List<MemoryEntity>

    @Query("UPDATE memories SET isArchived = :archived, updatedAtMillis = :nowMillis WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, nowMillis: Long)

    @Query("SELECT * FROM memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MemoryEntity?

    @Query("SELECT * FROM memories WHERE LOWER(subject) = LOWER(:subject) ORDER BY updatedAtMillis DESC")
    suspend fun findByExactSubject(subject: String): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MemoryEntity): Long

    @Update
    suspend fun update(entity: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM memories")
    suspend fun deleteAll()
}
