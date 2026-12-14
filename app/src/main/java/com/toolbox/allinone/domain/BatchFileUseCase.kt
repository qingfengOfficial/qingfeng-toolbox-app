package com.toolbox.allinone.domain

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.toolbox.allinone.data.db.BatchTaskEntity
import com.toolbox.allinone.filetools.BatchOperation
import com.toolbox.allinone.filetools.BatchTaskWorker
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.TimeUnit

class BatchFileUseCase(
    private val context: Context,
    private val gateway: BatchTaskGateway
) {
    suspend fun createTask(
        title: String,
        sourceUris: List<String>,
        sourceNames: List<String>,
        operations: List<BatchOperation>,
        outputTreeUri: String,
        enqueue: Boolean = true
    ): String {
        require(sourceUris.isNotEmpty()) { "至少选择一个文件" }
        require(sourceUris.size <= 200) { "单次最多处理 200 个文件" }
        require(operations.isNotEmpty()) { "至少添加一个操作" }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val entity = BatchTaskEntity(
            id = id,
            title = title.ifBlank { "批量文件任务" },
            sourceUrisJson = JSONArray(sourceUris).toString(),
            sourceNamesJson = JSONArray(sourceNames).toString(),
            operationsJson = JSONArray(operations.map { it.encode() }).toString(),
            outputTreeUri = outputTreeUri,
            status = "QUEUED",
            progress = 0,
            currentIndex = 0,
            totalCount = sourceUris.size,
            message = "等待执行",
            createdAt = now,
            updatedAt = now,
            isTemplate = false,
            templateName = ""
        )
        gateway.save(entity)
        if (enqueue) enqueueWork(context, id)
        return id
    }

    suspend fun saveTemplate(name: String, sourceUris: List<String>, sourceNames: List<String>, operations: List<BatchOperation>, outputTreeUri: String = ""): String {
        val id = "template_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        gateway.save(
            BatchTaskEntity(
                id = id,
                title = name,
                sourceUrisJson = JSONArray(sourceUris).toString(),
                sourceNamesJson = JSONArray(sourceNames).toString(),
                operationsJson = JSONArray(operations.map { it.encode() }).toString(),
                outputTreeUri = outputTreeUri,
                status = "TEMPLATE",
                progress = 0,
                currentIndex = 0,
                totalCount = sourceUris.size,
                message = "任务模板",
                createdAt = now,
                updatedAt = now,
                isTemplate = true,
                templateName = name
            )
        )
        return id
    }

    fun cancelWork(context: Context, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork("batch_task_$id")
    }

    suspend fun pauseWork(context: Context, id: String) {
        val task = gateway.find(id) ?: return
        gateway.markPaused(id, task.progress, task.currentIndex, "已暂停，可继续执行")
        cancelWork(context, id)
    }

    fun enqueueWork(context: Context, id: String) {
        val request = OneTimeWorkRequestBuilder<BatchTaskWorker>()
            .setInputData(workDataOf(BatchTaskWorker.KEY_TASK_ID to id))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("batch_task_$id", ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun importTemplate(entity: BatchTaskEntity, sourceUris: List<String>, sourceNames: List<String>, outputTreeUri: String): String =
        createTask(entity.title, sourceUris, sourceNames, decodeOperations(entity.operationsJson), outputTreeUri, enqueue = true)

    companion object {
        fun decodeOperations(json: String): List<BatchOperation> = runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) add(BatchOperation.decode(array.getString(i)))
            }
        }.getOrDefault(emptyList())
    }
}
