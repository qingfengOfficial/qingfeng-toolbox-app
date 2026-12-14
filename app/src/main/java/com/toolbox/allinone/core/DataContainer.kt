package com.toolbox.allinone.core

import android.content.Context
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.repository.AlarmRepository
import com.toolbox.allinone.data.repository.BatchTaskRepository
import com.toolbox.allinone.data.repository.ConversionTaskRepository
import com.toolbox.allinone.data.repository.MemoRepository
import com.toolbox.allinone.data.repository.NotificationRepository
import com.toolbox.allinone.data.repository.PreviewUsageRepository
import com.toolbox.allinone.data.media.MediaPlaybackRepository
import com.toolbox.allinone.data.reader.ReaderPreferencesRepository
import com.toolbox.allinone.lifetools.LifeToolRepository
import com.toolbox.allinone.statistics.StatisticsRepository

/** Data-layer composition root. Feature code never constructs Room/DAO objects directly. */
class DataContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppDatabase.get(appContext)
    }

    val alarmRepository: AlarmRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AlarmRepository(appContext, database.alarmDao())
    }

    val memoRepository: MemoRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MemoRepository(appContext, database.noteDao())
    }

    val conversionTaskRepository: ConversionTaskRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ConversionTaskRepository(database.conversionTaskDao())
    }

    val lifeToolRepository: LifeToolRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LifeToolRepository(database.lifeToolRecordDao())
    }

    val statisticsRepository: StatisticsRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StatisticsRepository(database)
    }

    val previewUsageRepository: PreviewUsageRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PreviewUsageRepository(database.previewUsageDao())
    }

    val readerPreferencesRepository: ReaderPreferencesRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ReaderPreferencesRepository(appContext)
    }

    val batchTaskRepository: BatchTaskRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        BatchTaskRepository(database.batchTaskDao())
    }

    val notificationRepository: NotificationRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        NotificationRepository(database.notificationRecordDao())
    }

    val mediaPlaybackRepository: MediaPlaybackRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MediaPlaybackRepository(appContext, previewUsageRepository)
    }
}
