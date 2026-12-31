package com.toolbox.allinone.domain

import com.toolbox.allinone.clock.AlarmItem
import com.toolbox.allinone.data.db.ConversionTaskEntity
import com.toolbox.allinone.data.db.LifeToolRecordEntity
import com.toolbox.chart.ChartDataset
import com.toolbox.chart.ChartPeriod
import com.toolbox.allinone.statistics.StatisticsSnapshot
import kotlinx.coroutines.flow.Flow

/** Small contracts shared by feature layers. Keep implementations in data/system layers. */
interface UseCase<in P, out R> {
    suspend operator fun invoke(params: P): R
}

interface SyncUseCase<in P, out R> {
    operator fun invoke(params: P): R
}

interface Repository<in Q, out R> {
    suspend fun get(query: Q): R
}

interface AlarmGateway {
    suspend fun load(): List<AlarmItem>
    suspend fun saveAll(items: List<AlarmItem>): Boolean
    suspend fun delete(id: Long)
}

interface StepGateway {
    fun start()
    fun stop()
}

interface MemoGateway {
    suspend fun loadActive(): List<com.toolbox.allinone.ui.screens.MemoItem>
    suspend fun trash(): List<com.toolbox.allinone.ui.screens.MemoItem>
    suspend fun clearAll()
}

interface LifeToolGateway {
    suspend fun all(): List<LifeToolRecordEntity>
    suspend fun byTool(toolId: String): List<LifeToolRecordEntity>
    suspend fun save(toolId: String, title: String, payload: String, reminderAt: Long? = null, lockedUntil: Long? = null, favorite: Boolean = false, id: String = java.util.UUID.randomUUID().toString()): LifeToolRecordEntity
    suspend fun update(item: LifeToolRecordEntity)
    suspend fun delete(id: String)
}

interface ConversionTaskGateway {
    val tasks: Flow<List<ConversionTaskEntity>>
    suspend fun save(task: ConversionTaskEntity)
    suspend fun updateState(id: String, status: String, progress: Int, message: String, updatedAt: Long)
    suspend fun clear()
    suspend fun delete(id: String)
}

interface StatisticsGateway {
    suspend fun load(period: ChartPeriod): StatisticsSnapshot
}
