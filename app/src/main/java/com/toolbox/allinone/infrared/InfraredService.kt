package com.toolbox.allinone.infrared

import android.content.Context
import android.os.Vibrator
import android.os.VibratorManager
import com.toolbox.allinone.infrared.data.GitHubFlipperIrDbSource
import com.toolbox.allinone.infrared.data.InfraredRepository
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.infrared.data.OnlineRemoteSummary
import com.toolbox.allinone.infrared.domain.IrTransmitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Feature facade: screen code talks to one use-case oriented service instead of Room/network/framework APIs. */
class InfraredService(context: Context) {
    private val appContext = context.applicationContext
    val transmitter: IrTransmitter = InfraredManager(appContext)
    private val repository = InfraredRepository(AppDatabase.get(appContext))
    val onlineSource = GitHubFlipperIrDbSource(appContext)

    suspend fun controllers(query: String): List<RemoteControllerEntity> = repository.controllers(query)

    suspend fun keys(controllerId: Long): List<RemoteKeyEntity> = repository.keys(controllerId)

    suspend fun deleteController(id: Long) = repository.deleteController(id)

    suspend fun initialize() = withContext(Dispatchers.IO) {
        (transmitter as? InfraredManager)?.seedBuiltInLibrary()
        val autoUpdate = appContext.getSharedPreferences("toolbox_prefs", 0).getBoolean("ir_auto_update", false)
        val stale = System.currentTimeMillis() - onlineSource.lastUpdate() > 24 * 60 * 60 * 1000L
        if (autoUpdate && stale) onlineSource.clearMetadataCache()
    }

    suspend fun searchOnline(category: String, brand: String, model: String): List<OnlineRemoteSummary> =
        onlineSource.search(category, brand, model)

    suspend fun importOnline(summary: OnlineRemoteSummary): Long {
        val remote = onlineSource.load(summary)
        require(remote.buttons.isNotEmpty()) { "在线遥控器没有可用的 raw/NEC 信号" }
        return repository.saveOnlineRemote(remote)
    }

    suspend fun saveImportedController(
        controller: com.toolbox.allinone.infrared.RemoteControllerEntity,
        keys: List<com.toolbox.allinone.infrared.RemoteKeyEntity>,
    ): Long = repository.saveImportedController(controller, keys)

    suspend fun exportAll(output: java.io.OutputStream) = repository.exportAll(output)

    suspend fun importAll(input: java.io.InputStream) = repository.importAll(input)

    suspend fun setFavorite(id: Long, favorite: Boolean) = repository.setFavorite(id, favorite)

    suspend fun clearHistory() = repository.clearHistory()

    fun vibrate(enabled: Boolean, durationMs: Long = 18L) {
        if (!enabled) return
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else appContext.getSystemService(Vibrator::class.java)
            vibrator?.vibrate(android.os.VibrationEffect.createOneShot(durationMs, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
