package com.toolbox.allinone.lifetools

import android.content.Context
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.db.LifeToolRecordDao
import com.toolbox.allinone.data.db.LifeToolRecordEntity
import com.toolbox.allinone.domain.LifeToolGateway
import java.util.UUID

class LifeToolRepository(private val dao: LifeToolRecordDao) : LifeToolGateway {
    /** @deprecated Prefer AppContainer lifeTools gateway for feature code. */
    @Deprecated("Use AppContainer lifeTools gateway for feature code")
    constructor(context: Context) : this(AppDatabase.get(context.applicationContext).lifeToolRecordDao())
    override suspend fun all(): List<LifeToolRecordEntity> = dao.all()

    override suspend fun byTool(toolId: String): List<LifeToolRecordEntity> = dao.byTool(toolId)

    override suspend fun save(
        toolId: String,
        title: String,
        payload: String,
        reminderAt: Long?,
        lockedUntil: Long?,
        favorite: Boolean,
        id: String
    ): LifeToolRecordEntity {
        val now = System.currentTimeMillis()
        return LifeToolRecordEntity(
            id = id.ifBlank { UUID.randomUUID().toString() },
            toolId = toolId,
            title = title,
            payload = payload,
            createdAt = now,
            updatedAt = now,
            reminderAt = reminderAt,
            favorite = favorite,
            lockedUntil = lockedUntil
        ).also { dao.upsert(it) }
    }

    override suspend fun update(item: LifeToolRecordEntity) =
        dao.upsert(item.copy(updatedAt = System.currentTimeMillis()))

    override suspend fun delete(id: String) = dao.delete(id)
}
