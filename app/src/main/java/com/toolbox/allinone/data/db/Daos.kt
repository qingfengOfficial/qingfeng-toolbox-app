package com.toolbox.allinone.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY pinned DESC, modifiedAt DESC")
    suspend fun getActive(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    suspend fun getTrash(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<NoteEntity>)

    @Query("UPDATE notes SET deletedAt = :deletedAt, modifiedAt = :modifiedAt WHERE id = :id")
    suspend fun moveToTrash(id: Long, deletedAt: Long, modifiedAt: Long)

    @Query("UPDATE notes SET deletedAt = NULL, modifiedAt = :modifiedAt WHERE id = :id")
    suspend fun restore(id: Long, modifiedAt: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteForever(id: Long)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAll(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AlarmEntity>)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun find(id: Long): AlarmEntity?

    @Query("DELETE FROM alarms")
    suspend fun deleteAll()

    @Insert
    suspend fun addHistory(item: AlarmHistoryEntity)

    @Query("SELECT * FROM alarm_history ORDER BY triggeredAt DESC LIMIT 200")
    suspend fun history(): List<AlarmHistoryEntity>
}

@Dao
interface StepDao {
    @Query("SELECT * FROM step_records ORDER BY dateKey DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<StepRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: StepRecordEntity)
}

@Dao
interface CityDao {
    @Query("SELECT * FROM cities ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CityEntity>)

    @Query("DELETE FROM cities WHERE adcode = :adcode")
    suspend fun delete(adcode: String)
}


@Dao
interface ConversionTaskDao {
    @Query("SELECT * FROM conversion_tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ConversionTaskEntity>>

    @Query("SELECT * FROM conversion_tasks ORDER BY createdAt DESC")
    suspend fun getAll(): List<ConversionTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: ConversionTaskEntity)

    @Query("UPDATE conversion_tasks SET status = :status, progress = :progress, message = :message, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateState(id: String, status: String, progress: Int, message: String, updatedAt: Long)

    @Query("DELETE FROM conversion_tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM conversion_tasks")
    suspend fun clear()
}

@Dao
interface LifeToolRecordDao {
    @Query("SELECT * FROM life_tool_records ORDER BY updatedAt DESC")
    suspend fun all(): List<LifeToolRecordEntity>

    @Query("SELECT * FROM life_tool_records WHERE toolId = :toolId ORDER BY updatedAt DESC")
    suspend fun byTool(toolId: String): List<LifeToolRecordEntity>

    @Query("SELECT * FROM life_tool_records WHERE id = :id LIMIT 1")
    suspend fun find(id: String): LifeToolRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LifeToolRecordEntity)

    @Query("DELETE FROM life_tool_records WHERE id = :id")
    suspend fun delete(id: String)
}


@Dao
interface BatchTaskDao {
    @Query("SELECT * FROM batch_tasks WHERE isTemplate = 0 ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<BatchTaskEntity>>

    @Query("SELECT * FROM batch_tasks WHERE isTemplate = 0 ORDER BY createdAt DESC")
    suspend fun allTasks(): List<BatchTaskEntity>

    @Query("SELECT * FROM batch_tasks WHERE id = :id LIMIT 1")
    suspend fun find(id: String): BatchTaskEntity?

    @Query("SELECT * FROM batch_tasks WHERE status IN ('QUEUED','RUNNING') AND isTemplate = 0 ORDER BY createdAt ASC LIMIT 1")
    suspend fun nextRunnable(): BatchTaskEntity?

    @Query("SELECT * FROM batch_tasks WHERE isTemplate = 1 ORDER BY createdAt DESC")
    fun observeTemplates(): Flow<List<BatchTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BatchTaskEntity)

    @Query("UPDATE batch_tasks SET status = :status, progress = :progress, currentIndex = :currentIndex, message = :message, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateState(id: String, status: String, progress: Int, currentIndex: Int, message: String, updatedAt: Long)

    @Query("DELETE FROM batch_tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE batch_tasks SET status = 'PAUSED', progress = :progress, currentIndex = :currentIndex, message = :message, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markPaused(id: String, progress: Int, currentIndex: Int, message: String, updatedAt: Long)

    @Query("DELETE FROM batch_tasks WHERE isTemplate = 0")
    suspend fun clearTasks()
}

@Dao
interface NotificationRecordDao {
    @Query("SELECT * FROM notification_records ORDER BY createdAt DESC LIMIT 500")
    fun observeAll(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT COUNT(*) FROM notification_records WHERE read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert
    suspend fun insert(item: NotificationRecordEntity): Long

    @Query("UPDATE notification_records SET read = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE notification_records SET read = 1 WHERE read = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notification_records")
    suspend fun clear()
}
