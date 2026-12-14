package com.toolbox.allinone.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "batch_tasks")
data class BatchTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sourceUrisJson: String,
    val sourceNamesJson: String,
    val operationsJson: String,
    val outputTreeUri: String,
    val status: String,
    val progress: Int,
    val currentIndex: Int,
    val totalCount: Int,
    val message: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isTemplate: Boolean = false,
    val templateName: String = ""
)

@Entity(tableName = "notification_records")
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val feature: String,
    val route: String,
    val createdAt: Long,
    val read: Boolean = false
)
