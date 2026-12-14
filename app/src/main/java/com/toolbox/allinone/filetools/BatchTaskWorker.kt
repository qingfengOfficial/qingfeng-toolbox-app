package com.toolbox.allinone.filetools

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.domain.BatchFileUseCase
import com.toolbox.allinone.notify.StatusNotifier
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BatchTaskWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return@withContext Result.failure()
        val container = AppContainer.from(applicationContext)
        val task = container.batchTasks.find(taskId) ?: return@withContext Result.failure()
        val tree = DocumentFile.fromTreeUri(applicationContext, Uri.parse(task.outputTreeUri))
            ?: return@withContext failure(container, task.id, "输出目录不可访问，请重新选择目录")
        val uris = jsonStrings(task.sourceUrisJson)
        val names = jsonStrings(task.sourceNamesJson)
        val operations = BatchFileUseCase.decodeOperations(task.operationsJson)
        if (uris.isEmpty() || operations.isEmpty()) return@withContext failure(container, task.id, "批量任务参数为空")
        container.batchTasks.updateState(task.id, "RUNNING", 1, task.currentIndex, "开始批量处理")
        var current = task.currentIndex.coerceIn(0, uris.size)
        try {
            while (current < uris.size) {
                if (isStopped) {
                    container.batchTasks.markPaused(task.id, ((current * 100) / uris.size).coerceIn(0, 99), current, "已暂停，可继续执行")
                    return@withContext Result.success()
                }
                var artifact = BatchArtifact(Uri.parse(uris[current]), names.getOrNull(current).orEmpty().ifBlank { "文件${current + 1}" })
                operations.forEachIndexed { operationIndex, operation ->
                    if (isStopped) {
                    container.batchTasks.markPaused(task.id, ((current * 100) / uris.size).coerceIn(0, 99), current, "已暂停，可继续执行")
                    return@withContext Result.success()
                }
                    val label = "${operation.title} · ${artifact.name}"
                    container.batchTasks.updateState(task.id, "RUNNING", ((current.toFloat() + operationIndex.toFloat() / operations.size) / uris.size * 100f).toInt().coerceIn(1, 99), current, label)
                    artifact = executeBatchOperation(applicationContext, artifact, operation, tree, current)
                }
                current++
                container.batchTasks.updateState(task.id, "RUNNING", (current * 100 / uris.size).coerceIn(1, 99), current, "已完成 $current/${uris.size}")
            }
            container.batchTasks.updateState(task.id, "SUCCEEDED", 100, current, "批量处理完成")
            StatusNotifier.show(applicationContext, "批量文件任务完成", "${task.title} · ${uris.size} 个文件", 9200 + task.id.hashCode().and(0x7FFF), StatusNotifier.Feature.FILE, route = "batch_tasks")
            Result.success()
        } catch (t: Throwable) {
            container.batchTasks.updateState(task.id, "FAILED", ((current * 100) / uris.size).coerceIn(0, 99), current, t.message ?: "任务失败")
            StatusNotifier.show(applicationContext, "批量文件任务失败", t.message ?: "请打开批量任务面板查看日志", 9300 + task.id.hashCode().and(0x7FFF), StatusNotifier.Feature.FILE, route = "batch_tasks")
            Result.failure()
        }
    }

    private suspend fun failure(container: AppContainer, id: String, message: String): Result {
        container.batchTasks.updateState(id, "FAILED", 0, 0, message)
        return Result.failure()
    }

    companion object {
        const val KEY_TASK_ID = "batch_task_id"
        private fun jsonStrings(json: String): List<String> = runCatching {
            val a = JSONArray(json)
            buildList { for (i in 0 until a.length()) add(a.getString(i)) }
        }.getOrDefault(emptyList())
    }
}
