package com.nosmith.nova.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, scheduledAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY scheduledAtMillis ASC")
    fun observePending(): Flow<List<ReminderEntity>>

    @Query(
        "SELECT * FROM reminders WHERE isCompleted = 0 AND isEnabled = 1 " +
            "AND repeatState IN ('PRE_ALERT', 'ALERTING', 'REPEATING') " +
            "ORDER BY scheduledAtMillis ASC LIMIT 1"
    )
    fun observeActiveAlert(): Flow<ReminderEntity?>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 AND isEnabled = 1")
    suspend fun getAllActiveForScheduling(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReminderEntity): Long

    @Update
    suspend fun update(entity: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminders WHERE isCompleted = 1")
    suspend fun clearCompleted()
}
