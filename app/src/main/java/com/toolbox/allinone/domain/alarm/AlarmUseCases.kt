package com.toolbox.allinone.domain.alarm

import android.content.Context
import com.toolbox.allinone.clock.AlarmItem
import com.toolbox.allinone.clock.AlarmScheduler
import com.toolbox.allinone.data.repository.AlarmRepository
import com.toolbox.allinone.domain.AlarmGateway
import com.toolbox.allinone.domain.BusinessException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AlarmUseCases(
    context: Context,
    private val repository: AlarmRepository
) : AlarmGateway {
    private val app = context.applicationContext

    override suspend fun load(): List<AlarmItem> = withContext(Dispatchers.IO) {
        runCatching { repository.load() }.getOrElse { throw BusinessException.AlarmSchedule("读取闹钟失败", it) }
    }

    override suspend fun saveAll(items: List<AlarmItem>): Boolean = withContext(Dispatchers.IO) {
        try {
            repository.saveAll(items)
            val scheduleResults = AlarmScheduler.rescheduleAll(app, items)
            if (scheduleResults.any { it == com.toolbox.allinone.clock.AlarmScheduleResult.FAILED }) {
                throw IllegalStateException("部分闹钟未能安排，请检查系统权限或日志")
            }
            true
        } catch (t: Throwable) {
            throw BusinessException.AlarmSchedule("保存并调度闹钟失败", t)
        }
    }

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        try {
            repository.delete(id)
            AlarmScheduler.cancel(app, id)
        } catch (t: Throwable) {
            throw BusinessException.AlarmSchedule("删除闹钟失败", t)
        }
    }
}
