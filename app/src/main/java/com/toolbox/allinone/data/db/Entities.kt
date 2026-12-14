package com.toolbox.allinone.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val content: String,
    val category: String,
    val color: Int,
    val pinned: Boolean,
    val createdAt: Long,
    val modifiedAt: Long,
    val deletedAt: Long? = null,
    val checklistJson: String = "[]",
    val tags: String = "",
    val isMarkdown: Boolean = false
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey val id: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val enabled: Boolean,
    val repeatDays: String,
    val vibrate: Boolean,
    val ringtone: String,
    val snoozeMinutes: Int = 5
)

@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val historyId: Long = 0,
    val alarmId: Long,
    val triggeredAt: Long,
    val action: String
)

@Entity(tableName = "step_records")
data class StepRecordEntity(
    @PrimaryKey val dateKey: String,
    val steps: Int,
    val distanceKm: Double,
    val calories: Double,
    val activeMinutes: Int
)

@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey val adcode: String,
    val name: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
    val isLocation: Boolean = false,
    val sortOrder: Int = 0,
    val favorite: Boolean = true
)


@Entity(tableName = "conversion_tasks")
data class ConversionTaskEntity(
    @PrimaryKey val id: String,
    val sourceUri: String,
    val sourceName: String,
    val sourceExtension: String,
    val targetExtension: String,
    val outputUri: String,
    val status: String,
    val progress: Int,
    val outputPath: String = "",
    val message: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
