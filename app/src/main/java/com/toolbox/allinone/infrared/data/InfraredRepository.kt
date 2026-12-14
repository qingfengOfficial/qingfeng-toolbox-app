package com.toolbox.allinone.infrared.data

import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.infrared.RemoteControllerEntity
import com.toolbox.allinone.infrared.RemoteKeyEntity
import com.toolbox.allinone.infrared.IrFileCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InfraredRepository(private val db: AppDatabase) {
    suspend fun controllers(query: String): List<RemoteControllerEntity> = withContext(Dispatchers.IO) {
        if (query.isBlank()) db.remoteControllerDao().getAll() else db.remoteControllerDao().search(query)
    }

    suspend fun keys(controllerId: Long): List<RemoteKeyEntity> = withContext(Dispatchers.IO) {
        db.remoteKeyDao().getForController(controllerId)
    }

    suspend fun saveOnlineRemote(remote: OnlineRemote): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val controllerId = db.remoteControllerDao().upsert(
            RemoteControllerEntity(
                name = remote.name,
                deviceType = remote.category,
                brand = remote.brand,
                carrierFrequency = remote.buttons.firstOrNull()?.carrierFrequency ?: 38_000,
                isCustom = false,
                groupName = remote.category,
                createdAt = now,
                updatedAt = now
            )
        )
        remote.buttons.forEachIndexed { index, button ->
            db.remoteKeyDao().upsert(
                RemoteKeyEntity(
                    controllerId = controllerId,
                    keyName = button.name,
                    rawIrData = button.rawTimings.joinToString(","),
                    carrierFrequency = button.carrierFrequency,
                    repeatEnable = button.name.contains("VOL", true) || button.name.contains("频道"),
                    sortOrder = index
                )
            )
        }
        controllerId
    }

    suspend fun deleteController(id: Long) = withContext(Dispatchers.IO) {
        db.remoteKeyDao().deleteForController(id)
        db.remoteControllerDao().delete(id)
    }

    suspend fun saveImportedController(
        controller: RemoteControllerEntity,
        keys: List<RemoteKeyEntity>,
    ): Long = withContext(Dispatchers.IO) {
        val id = db.remoteControllerDao().upsert(controller)
        keys.forEachIndexed { index, key ->
            db.remoteKeyDao().upsert(key.copy(controllerId = id, sortOrder = index))
        }
        id
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = withContext(Dispatchers.IO) {
        db.remoteControllerDao().setFavorite(id, favorite)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        db.irHistoryDao().clear()
    }

    suspend fun exportAll(output: java.io.OutputStream) = withContext(Dispatchers.IO) {
        IrFileCodec.exportAll(db, output)
    }

    suspend fun importAll(input: java.io.InputStream) = withContext(Dispatchers.IO) {
        IrFileCodec.importAll(db, input)
    }

    suspend fun recentHistory(limit: Int = 50) = db.irHistoryDao().recent(limit)
}
