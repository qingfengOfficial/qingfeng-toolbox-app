package com.toolbox.allinone.data.repository

import com.toolbox.allinone.data.db.PreviewUsageDao
import com.toolbox.allinone.data.db.PreviewUsageEntity
import com.toolbox.allinone.domain.MediaPlaybackSession
import com.toolbox.allinone.domain.PreviewUsageGateway

class PreviewUsageRepository(private val dao: PreviewUsageDao) : PreviewUsageGateway {
    override suspend fun recordPlayback(uri: String, fileName: String, durationMs: Long, completed: Boolean) {
        insert(uri, fileName, "media", durationMs, completed)
    }

    override suspend fun recordReading(uri: String, fileName: String, durationMs: Long, completed: Boolean) {
        insert(uri, fileName, "reader", durationMs, completed)
    }

    override suspend fun mediaSessions(start: Long, end: Long): List<MediaPlaybackSession> {
        if (end < start) return emptyList()
        return dao.mediaSessionsBetween(start, end).map { row ->
            MediaPlaybackSession(
                uri = row.uri,
                fileName = row.fileName,
                durationMs = row.durationMs,
                startedAt = row.startedAt,
                endedAt = row.endedAt,
                completed = row.completed,
            )
        }
    }

    override suspend fun clearMediaSessions(): Boolean {
        return runCatching { dao.deleteMediaSessions() >= 0 }.getOrDefault(false)
    }

    private suspend fun insert(uri: String, fileName: String, type: String, durationMs: Long, completed: Boolean) {
        val end = System.currentTimeMillis()
        dao.insert(
            PreviewUsageEntity(
                uri = uri,
                fileName = fileName,
                usageType = type,
                durationMs = durationMs.coerceAtLeast(0L),
                startedAt = end - durationMs.coerceAtLeast(0L),
                endedAt = end,
                completed = completed,
            )
        )
    }
}
