package com.toolbox.allinone.domain

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 任务中心 — 统一接管所有耗时任务（文件转换、批量复制、局域网传输、垃圾清理等）。
 *
 * UI 层通过 [TaskCenter] 单例注册任务、监听进度、取消任务，
 * 不再各自维护状态和通知栏。
 */
data class TaskEntry(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val type: TaskType,
    val totalBytes: Long? = null,
    val processedBytes: Long? = null,
    val progress: Int = 0,
    val state: ModuleState = ModuleState.Idle,
    val canCancel: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

enum class TaskType {
    FILE_CONVERT,
    FILE_COPY,
    LAN_TRANSFER,
    FILE_SCAN,
    GARBAGE_CLEAN,
    BATCH_PROCESS
}

object TaskCenter {
    private val _tasks = MutableStateFlow<List<TaskEntry>>(emptyList())
    val tasks: StateFlow<List<TaskEntry>> = _tasks.asStateFlow()

    fun register(entry: TaskEntry) {
        _tasks.value = _tasks.value.filterNot { it.id == entry.id } + entry
    }

    fun update(id: String, state: ModuleState, progress: Int? = null, processedBytes: Long? = null) {
        _tasks.value = _tasks.value.map { if (it.id == id) it.copy(
            state = state,
            progress = progress ?: it.progress,
            processedBytes = processedBytes ?: it.processedBytes
        ) else it }
    }

    fun remove(id: String) {
        _tasks.value = _tasks.value.filterNot { it.id == id }
    }

    fun running(): List<TaskEntry> = _tasks.value.filter {
        it.state is ModuleState.Running || it.state is ModuleState.Loading
    }

    fun completed(): List<TaskEntry> = _tasks.value.filter {
        it.state is ModuleState.Success || it.state is ModuleState.Failed || it.state is ModuleState.Cancelled
    }
}