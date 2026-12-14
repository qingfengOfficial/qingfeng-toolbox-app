package com.toolbox.allinone.data.repository

import com.toolbox.allinone.data.db.ConversionTaskDao
import com.toolbox.allinone.data.db.ConversionTaskEntity
import com.toolbox.allinone.domain.ConversionTaskGateway
import kotlinx.coroutines.flow.Flow

/** Reactive access to persistent conversion task state. */
class ConversionTaskRepository(private val dao: ConversionTaskDao) : ConversionTaskGateway {
    override val tasks: Flow<List<ConversionTaskEntity>> = dao.observeAll()

    override suspend fun save(task: ConversionTaskEntity) = dao.upsert(task)

    override suspend fun updateState(
        id: String,
        status: String,
        progress: Int,
        message: String,
        updatedAt: Long
    ) = dao.updateState(id, status, progress, message, updatedAt)

    override suspend fun clear() = dao.clear()

    override suspend fun delete(id: String) = dao.delete(id)
}
