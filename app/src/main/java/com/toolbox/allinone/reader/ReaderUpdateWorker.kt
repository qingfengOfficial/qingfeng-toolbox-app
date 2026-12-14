package com.toolbox.allinone.reader

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.Constraints
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.QfRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Lightweight 12-hour source check. It only fetches tables of contents, not chapter bodies,
 * and is capped so a slow site cannot hold the worker for the whole execution window.
 */
class ReaderUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            val library = ReaderLibraryRepository(applicationContext)
            val books = library.all().filter { readerSourceTarget(it) != null }.take(8)
            if (books.isEmpty()) return@runCatching ListenableWorker.Result.success()
            val pool = AppContainer.from(applicationContext).readerBookSourceEnginePool
            val store = ReaderUpdateStore(applicationContext)
            val updates = mutableListOf<ReaderUpdateResult>()
            for (book in books) {
                if (isStopped) break
                runCatching { checkReaderBookUpdate(pool, store, book) }
                    .getOrNull()
                    ?.takeIf { it.hasUpdate }
                    ?.let { updates += it }
            }
            if (updates.isNotEmpty()) {
                val first = updates.first()
                val message = if (updates.size == 1) {
                    "《${first.book.title}》有更新：${first.latestTitle.ifBlank { "新章节" }}"
                } else {
                    "《${first.book.title}》等 ${updates.size} 本书有更新，点开查看"
                }
                StatusNotifier.show(
                    applicationContext,
                    "阅读更新提醒",
                    message,
                    7402,
                    StatusNotifier.Feature.TOOLS,
                    route = QfRoutes.READER_SOURCE_CENTER,
                )
            }
            ListenableWorker.Result.success()
        }.getOrElse { ListenableWorker.Result.retry() }
    }
}

object ReaderUpdateScheduler {
    private const val PREFS = "reader_source_updates_v1"
    private const val AUTO_KEY = "auto_check_enabled"
    private const val UNIQUE_WORK = "reader_source_update_check"

    fun isEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(AUTO_KEY, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(AUTO_KEY, enabled).apply()
        if (!enabled) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<ReaderUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
