package com.toolbox.allinone.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "life_tool_records")
data class LifeToolRecordEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val title: String,
    val payload: String,
    val createdAt: Long,
    val updatedAt: Long,
    val reminderAt: Long? = null,
    val favorite: Boolean = false,
    val lockedUntil: Long? = null
)
