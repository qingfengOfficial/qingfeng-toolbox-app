package com.toolbox.allinone.data.repository

import com.toolbox.allinone.data.db.BatchTaskDao
import com.toolbox.allinone.data.db.BatchTaskEntity
import com.toolbox.allinone.data.db.NotificationRecordDao
import com.toolbox.allinone.data.db.NotificationRecordEntity
import com.toolbox.allinone.domain.BatchTaskGateway
import com.toolbox.allinone.domain.NotificationGateway
import kotlinx.coroutines.flow.Flow

class BatchTaskRepository(private val dao: BatchTaskDao) : BatchTaskGateway {
    override val tasks: Flow<List<BatchTaskEntity>> = dao.observeTasks()
    override val templates: Flow<List<BatchTaskEntity>> = dao.observeTemplates()
    override suspend fun save(task: BatchTaskEntity) = dao.upsert(task)
    override suspend fun find(id: String): BatchTaskEntity? = dao.find(id)
    override suspend fun updateState(id: String, status: String, progress: Int, currentIndex: Int, message: String) =
        dao.updateState(id, status, progress, currentIndex, message, System.currentTimeMillis())
    override suspend fun delete(id: String) = dao.delete(id)
    override suspend fun markPaused(id: String, progress: Int, currentIndex: Int, message: String) = dao.markPaused(id, progress, currentIndex, message, System.currentTimeMillis())
    override suspend fun clearTasks() = dao.clearTasks()
}

class NotificationRepository(private val dao: NotificationRecordDao) : NotificationGateway {
    override val records: Flow<List<NotificationRecordEntity>> = dao.observeAll()
    override val unreadCount: Flow<Int> = dao.observeUnreadCount()
    override suspend fun insert(title: String, message: String, feature: String, route: String): Long =
        dao.insert(NotificationRecordEntity(title = title, message = message, feature = feature, route = route, createdAt = System.currentTimeMillis()))
    override suspend fun markRead(id: Long) = dao.markRead(id)
    override suspend fun markAllRead() = dao.markAllRead()
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun clear() = dao.clear()
}
