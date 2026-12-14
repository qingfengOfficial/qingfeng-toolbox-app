package com.toolbox.allinone.core

import android.content.Context
import com.toolbox.allinone.ToolboxApp
import com.toolbox.allinone.reader.ReaderRuntimeContainer
import com.toolbox.allinone.reader.ReaderBookSourceRepository
import com.toolbox.allinone.reader.ReaderBookSourceEnginePool
import com.toolbox.allinone.domain.AlarmGateway
import com.toolbox.allinone.domain.ConversionTaskGateway
import com.toolbox.allinone.domain.LifeToolGateway
import com.toolbox.allinone.domain.MemoGateway
import com.toolbox.allinone.domain.StatisticsGateway
import com.toolbox.allinone.domain.StepGateway
import com.toolbox.allinone.domain.MediaRepository
import com.toolbox.allinone.domain.PreviewUsageGateway
import com.toolbox.allinone.domain.ReaderPreferencesGateway
import com.toolbox.allinone.infrared.InfraredService
import com.toolbox.allinone.domain.BatchTaskGateway
import com.toolbox.allinone.domain.NotificationGateway

/**
 * Thin application facade. It owns only applicationContext and lazily composes
 * domain/data/system sub-containers. UI never constructs Room or services.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val data: DataContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DataContainer(appContext)
    }
    private val domain: DomainContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DomainContainer(appContext, data)
    }
    private val system: SystemContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SystemContainer(appContext)
    }
    private val readerRuntime: ReaderRuntimeContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ReaderRuntimeContainer(appContext)
    }

    val alarm: AlarmGateway get() = domain.alarm
    val steps: StepGateway get() = domain.steps
    val memo: MemoGateway get() = domain.memo
    val lifeTools: LifeToolGateway get() = domain.lifeTools
    val conversionTasks: ConversionTaskGateway get() = domain.conversionTasks
    val statistics: StatisticsGateway get() = domain.statistics
    val media: MediaRepository get() = domain.media
    val previewUsage: PreviewUsageGateway get() = domain.previewUsage
    val readerPreferences: ReaderPreferencesGateway get() = domain.readerPreferences
    val readerBookSourceRepository: ReaderBookSourceRepository get() = readerRuntime.bookSourceRepository
    val readerBookSourceEnginePool: ReaderBookSourceEnginePool get() = readerRuntime.bookSourceEnginePool
    val batchTasks: BatchTaskGateway get() = domain.batchTasks
    val notifications: NotificationGateway get() = domain.notifications

    /** Hardware feature remains a system capability; it is still lazily initialized. */
    val infrared: InfraredService get() = system.infrared

    companion object {
        fun from(context: Context): AppContainer =
            (context.applicationContext as? ToolboxApp)?.container
                ?: AppContainer(context.applicationContext)
    }
}
