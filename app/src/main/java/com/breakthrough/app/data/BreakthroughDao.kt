package com.breakthrough.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BreakthroughDao {

    // VIP Contacts
    @Query("SELECT * FROM vip_contacts ORDER BY name ASC")
    fun observeVipContacts(): Flow<List<VipContactEntity>>

    @Query("SELECT * FROM vip_contacts")
    suspend fun getAllVipContacts(): List<VipContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVipContact(contact: VipContactEntity)

    @Delete
    suspend fun deleteVipContact(contact: VipContactEntity)

    // Urgent Keywords
    @Query("SELECT * FROM urgent_keywords ORDER BY id ASC")
    fun observeUrgentKeywords(): Flow<List<UrgentKeywordEntity>>

    @Query("SELECT * FROM urgent_keywords WHERE enabled = 1")
    suspend fun getEnabledKeywords(): List<UrgentKeywordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKeyword(keyword: UrgentKeywordEntity)

    @Delete
    suspend fun deleteKeyword(keyword: UrgentKeywordEntity)

    // Schedules
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeSchedules(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules WHERE enabled = 1")
    suspend fun getEnabledSchedules(): List<FocusScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: FocusScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: FocusScheduleEntity)

    // Breakthrough & Silenced Logs
    @Query("SELECT * FROM breakthrough_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeLogs(): Flow<List<BreakthroughLogEntity>>

    @Insert
    suspend fun insertLog(log: BreakthroughLogEntity)

    @Query("DELETE FROM breakthrough_logs WHERE timestampMs < :olderThanMs")
    suspend fun deleteLogsOlderThan(olderThanMs: Long)

    // QuietHours Digest
    @Query("SELECT * FROM digest_items ORDER BY timestampMs DESC LIMIT 200")
    fun observeDigestItems(): Flow<List<DigestItemEntity>>

    @Query("SELECT * FROM digest_items WHERE delivered = 0 ORDER BY timestampMs ASC")
    suspend fun getUndeliveredDigestItems(): List<DigestItemEntity>

    @Query("SELECT COUNT(*) FROM digest_items WHERE delivered = 0")
    fun observeUndeliveredDigestCount(): Flow<Int>

    @Insert
    suspend fun insertDigestItem(item: DigestItemEntity)

    @Query("UPDATE digest_items SET delivered = 1 WHERE delivered = 0")
    suspend fun markAllDigestDelivered()

    @Query("DELETE FROM digest_items")
    suspend fun clearDigestItems()

    // Repeat-call tracking
    @Query("SELECT timestampMs FROM recent_call_attempts WHERE normalizedNumber = :normalizedNumber AND timestampMs >= :sinceMs")
    suspend fun getRecentCallTimestamps(normalizedNumber: String, sinceMs: Long): List<Long>

    @Insert
    suspend fun insertCallAttempt(attempt: RecentCallAttemptEntity)

    @Query("DELETE FROM recent_call_attempts WHERE timestampMs < :olderThanMs")
    suspend fun pruneOldCallAttempts(olderThanMs: Long)
}
