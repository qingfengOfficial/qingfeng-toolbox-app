package com.toolbox.allinone.filetools

import android.content.Context
import android.net.Uri
import androidx.work.*
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.data.db.ConversionTaskEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.UUID

object ConversionQueue {
    internal const val KEY_ID = "task_id"
    internal const val KEY_SOURCE_URI = "source_uri"
    internal const val KEY_SOURCE_NAME = "source_name"
    internal const val KEY_TARGET = "target_ext"
    internal const val KEY_OUTPUT_URI = "output_uri"

    suspend fun cancel(context: Context, taskId: String) = withContext(Dispatchers.IO) {
        val workManager = WorkManager.getInstance(context)
        val uniqueName = "conversion_$taskId"
        workManager.cancelUniqueWork(uniqueName).result.get()
        val workInfos = workManager.getWorkInfosForUniqueWork(uniqueName).get()
        if (workInfos.any { it.state == WorkInfo.State.CANCELLED }) {
            AppContainer.from(context).conversionTasks.updateState(
                taskId,
                "CANCELLED",
                0,
                "用户已取消转换",
                System.currentTimeMillis(),
            )
        }
    }

    suspend fun enqueue(context: Context, source: FileDescriptor, targetExtension: String, outputUri: Uri): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        AppContainer.from(context).conversionTasks.save(
            ConversionTaskEntity(id, source.uri.toString(), source.name, source.extension, targetExtension.removePrefix("."), outputUri.toString(), "QUEUED", 0, "", "等待执行", now, now)
        )
        val input = workDataOf(
            KEY_ID to id,
            KEY_SOURCE_URI to source.uri.toString(),
            KEY_SOURCE_NAME to source.name,
            KEY_TARGET to targetExtension.removePrefix("."),
            KEY_OUTPUT_URI to outputUri.toString()
        )
        val request = OneTimeWorkRequestBuilder<ConversionWorker>()
            .setInputData(input)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, java.time.Duration.ofSeconds(10))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("conversion_$id", ExistingWorkPolicy.REPLACE, request)
        return id
    }
}

class ConversionWorker(private val appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getString(ConversionQueue.KEY_ID)
        val sourceUri = inputData.getString(ConversionQueue.KEY_SOURCE_URI)
        val sourceName = inputData.getString(ConversionQueue.KEY_SOURCE_NAME)
        val target = inputData.getString(ConversionQueue.KEY_TARGET)
        val outputUri = inputData.getString(ConversionQueue.KEY_OUTPUT_URI)
        if (taskId == null || sourceUri == null || sourceName == null || target == null || outputUri == null) return@withContext Result.failure()

        val tasks = AppContainer.from(appContext).conversionTasks
        tasks.updateState(taskId, "RUNNING", 5, "正在准备文件", System.currentTimeMillis())
        return@withContext try {
            currentCoroutineContext().ensureActive()
            val source = FileTypeDetector.detect(appContext.contentResolver, Uri.parse(sourceUri), sourceName)
            currentCoroutineContext().ensureActive()
            tasks.updateState(taskId, "RUNNING", 20, "正在转换", System.currentTimeMillis())

            // FFmpeg statistics arrive on a native callback thread. A conflated channel keeps
            // only the newest media-time sample and avoids one database write per frame.
            val mediaTimeUpdates = Channel<Long>(Channel.CONFLATED)
            val progressCollector = launch(Dispatchers.IO) {
                var lastWriteAt = 0L
                for (mediaTimeMillis in mediaTimeUpdates) {
                    val now = System.currentTimeMillis()
                    if (now - lastWriteAt < 900L) continue
                    lastWriteAt = now
                    val totalSeconds = (mediaTimeMillis / 1000L).coerceAtLeast(0L)
                    val hours = totalSeconds / 3600L
                    val minutes = (totalSeconds % 3600L) / 60L
                    val seconds = totalSeconds % 60L
                    val timeLabel = if (hours > 0) {
                        "%02d:%02d:%02d".format(hours, minutes, seconds)
                    } else {
                        "%02d:%02d".format(minutes, seconds)
                    }
                    runCatching {
                        tasks.updateState(
                            taskId, "RUNNING", 20, "媒体转码中 · 已处理 $timeLabel", System.currentTimeMillis()
                        )
                    }
                }
            }
            try {
                appContext.contentResolver.openOutputStream(Uri.parse(outputUri))?.use { out ->
                    FileConverter.convert(
                        appContext.contentResolver, source, target, out, appContext.cacheDir,
                        onMediaProgressMillis = { mediaTimeUpdates.trySend(it) },
                    )
                } ?: error("无法创建输出文件")
            } finally {
                mediaTimeUpdates.close()
                progressCollector.join()
            }
            tasks.updateState(taskId, "SUCCEEDED", 100, "转换完成", System.currentTimeMillis())
            Result.success()
        } catch (cancelled: CancellationException) {
            // Preserve cancellation semantics so WorkManager records a stopped task, not a failure.
            withContext(NonCancellable) {
                runCatching { appContext.contentResolver.delete(Uri.parse(outputUri), null, null) }
                tasks.updateState(taskId, "CANCELLED", 0, "用户已取消转换", System.currentTimeMillis())
            }
            throw cancelled
        } catch (t: Throwable) {
            // A failed conversion must not leave a truncated document that looks like a valid result.
            runCatching { appContext.contentResolver.delete(Uri.parse(outputUri), null, null) }
            tasks.updateState(taskId, "FAILED", 0, t.message ?: "转换失败", System.currentTimeMillis())
            Result.failure(workDataOf("error" to (t.message ?: "转换失败")))
        }
    }
}
