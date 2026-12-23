package com.breakthrough.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vip_contacts")
data class VipContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String
)

@Entity(tableName = "urgent_keywords")
data class UrgentKeywordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    val enabled: Boolean = true
)

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val modeName: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val enabled: Boolean = true
)

@Entity(tableName = "breakthrough_logs")
data class BreakthroughLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val type: String,       // "CALL" or "NOTIFICATION"
    val source: String,     // Phone number, contact, or app name
    val summary: String,    // Rule or preview
    val outcome: String,    // "BREAKTHROUGH" or "SILENCED"
    val reason: String      // BreakthroughReason.label
)

@Entity(tableName = "digest_items")
data class DigestItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val delivered: Boolean = false
)

@Entity(tableName = "recent_call_attempts")
data class RecentCallAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val timestampMs: Long
)
