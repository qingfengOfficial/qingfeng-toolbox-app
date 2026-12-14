package com.toolbox.allinone.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.exoplayer.scheduler.Scheduler
import com.toolbox.allinone.R

/**
 * HLS/DASH 离线缓存的前台服务。任务本身由 Media3 DownloadManager 持久化；
 * 这个服务只负责在前台推进队列并显示真实进度。
 */
class VideoOfflineDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
) {
    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun getDownloadManager(): DownloadManager = VideoOfflineDownloads.downloadManager(this)

    override fun getScheduler(): Scheduler = NoopScheduler

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int,
    ): Notification {
        ensureChannel()
        return DownloadNotificationHelper(this, CHANNEL_ID).buildProgressNotification(
            this,
            R.drawable.ic_notify_file,
            null,
            "正在缓存 HLS/DASH 视频",
            downloads,
            notMetRequirements,
        )
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "视频离线缓存",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "HLS/DASH 视频缓存进度"
                    setShowBadge(false)
                }
            )
        }
    }

    private object NoopScheduler : Scheduler {
        override fun schedule(
            requirements: Requirements,
            jobId: String,
            jobName: String,
        ): Boolean = false

        override fun cancel(): Boolean = false

        override fun getSupportedRequirements(requirements: Requirements): Requirements = requirements
    }

    companion object {
        const val CHANNEL_ID = "video_offline_downloads"
        const val FOREGROUND_NOTIFICATION_ID = 27501
    }
}
