package com.toolbox.allinone.domain

import com.toolbox.allinone.data.db.BatchTaskEntity
import com.toolbox.allinone.data.db.NotificationRecordEntity
import kotlinx.coroutines.flow.Flow

interface BatchTaskGateway {
    val tasks: Flow<List<BatchTaskEntity>>
    val templates: Flow<List<BatchTaskEntity>>
    suspend fun save(task: BatchTaskEntity)
    suspend fun find(id: String): BatchTaskEntity?
    suspend fun updateState(id: String, status: String, progress: Int, currentIndex: Int, message: String)
    suspend fun delete(id: String)
    suspend fun markPaused(id: String, progress: Int, currentIndex: Int, message: String)
    suspend fun clearTasks()
}

interface NotificationGateway {
    val records: Flow<List<NotificationRecordEntity>>
    val unreadCount: Flow<Int>
    suspend fun insert(title: String, message: String, feature: String, route: String): Long
    suspend fun markRead(id: Long)
    suspend fun markAllRead()
    suspend fun delete(id: Long)
    suspend fun clear()
}
