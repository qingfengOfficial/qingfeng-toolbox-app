package com.toolbox.allinone.infrared

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "remote_controllers")
data class RemoteControllerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val deviceType: String,
    val brand: String,
    val carrierFrequency: Int = 38_000,
    val isCustom: Boolean = false,
    val favorite: Boolean = false,
    val groupName: String = "电视",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "remote_keys")
data class RemoteKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val controllerId: Long,
    val keyName: String,
    val iconRes: String = "remote",
    val rawIrData: String,
    val carrierFrequency: Int = 38_000,
    val repeatEnable: Boolean = false,
    val repeatDelay: Long = 120L,
    val sortOrder: Int = 0
)

@Entity(tableName = "ir_macros")
data class IrMacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val macroName: String,
    val keySequence: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ir_history")
data class IrHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val controllerId: Long?,
    val keyName: String,
    val carrierFrequency: Int,
    val pulseCount: Int,
    val sentAt: Long = System.currentTimeMillis(),
    val success: Boolean,
    val error: String? = null
)
