package com.toolbox.allinone.core

import android.content.Context
import com.toolbox.allinone.domain.AlarmGateway
import com.toolbox.allinone.domain.ConversionTaskGateway
import com.toolbox.allinone.domain.LifeToolGateway
import com.toolbox.allinone.domain.MemoGateway
import com.toolbox.allinone.domain.StatisticsGateway
import com.toolbox.allinone.domain.StepGateway
import com.toolbox.allinone.domain.alarm.AlarmUseCases
import com.toolbox.allinone.domain.health.StepUseCases
import com.toolbox.allinone.domain.MediaRepository
import com.toolbox.allinone.domain.PreviewUsageGateway
import com.toolbox.allinone.domain.ReaderPreferencesGateway
import com.toolbox.allinone.domain.BatchTaskGateway
import com.toolbox.allinone.domain.NotificationGateway

/** Domain-layer composition root. Public members are contracts rather than implementation classes. */
class DomainContainer(
    context: Context,
    private val data: DataContainer
) {
    private val appContext = context.applicationContext

    val alarm: AlarmGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AlarmUseCases(appContext, data.alarmRepository)
    }

    val steps: StepGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StepUseCases(appContext)
    }

    val memo: MemoGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.memoRepository
    }

    val lifeTools: LifeToolGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.lifeToolRepository
    }

    val conversionTasks: ConversionTaskGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.conversionTaskRepository
    }

    val statistics: StatisticsGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.statisticsRepository
    }

    val media: MediaRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.mediaPlaybackRepository
    }

    val previewUsage: PreviewUsageGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.previewUsageRepository
    }

    val readerPreferences: ReaderPreferencesGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.readerPreferencesRepository
    }

    val batchTasks: BatchTaskGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.batchTaskRepository
    }

    val notifications: NotificationGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        data.notificationRepository
    }
}
