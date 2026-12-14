package com.toolbox.allinone.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "preview_usage")
data class PreviewUsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val fileName: String,
    val usageType: String,
    val durationMs: Long,
    val startedAt: Long,
    val endedAt: Long,
    val completed: Boolean,
)
