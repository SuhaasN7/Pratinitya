package com.suhaas.pratinitya.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.suhaas.pratinitya.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerAtMillis ASC")
    fun getRemindersForTask(taskId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerAtMillis ASC")
    suspend fun getRemindersForTaskOnce(taskId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :reminderId")
    suspend fun getReminderById(reminderId: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 ORDER BY triggerAtMillis ASC")
    suspend fun getAllEnabledReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isTriggered = 0 AND triggerAtMillis > :nowMillis ORDER BY triggerAtMillis ASC")
    suspend fun getActiveFutureReminders(nowMillis: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isTriggered = 0 AND triggerAtMillis <= :nowMillis ORDER BY triggerAtMillis ASC")
    suspend fun getDueReminders(nowMillis: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isTriggered = 0 ORDER BY triggerAtMillis ASC")
    fun getUpcomingReminders(): Flow<List<ReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET isTriggered = 1 WHERE id = :reminderId")
    suspend fun markTriggered(reminderId: Long)

    @Query("UPDATE reminders SET isTriggered = 1 WHERE id = :reminderId AND isEnabled = 1 AND isTriggered = 0")
    suspend fun claimReminderIfUntriggered(reminderId: Long): Int

    @Query("UPDATE reminders SET isTriggered = 1 WHERE taskId = :taskId AND triggerAtMillis <= :nowMillis AND isTriggered = 0")
    suspend fun markPastRemindersTriggeredForTask(taskId: Long, nowMillis: Long)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)
}
