package com.toolbox.allinone.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.toolbox.allinone.MainActivity
import com.toolbox.allinone.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** 参考版 新增短剧预约上线文案；集中管理便于与资源逐字核对。 */
internal const val SHORT_DRAMA_RELEASE_ACTION = "已上线，去看看"
internal const val SHORT_DRAMA_UPDATE_CHANNEL_NAME = "短剧更新"
internal const val SHORT_DRAMA_UPDATE_CHANNEL_DESC = "追剧有新集、预约的短剧上线时提醒"

internal fun shortDramaReleaseCountText(count: Int): String =
    "已上线，共 ${count.coerceAtLeast(0)} 集"

internal fun shortDramaReleasesSummaryText(count: Int): String =
    "${count.coerceAtLeast(0)} 部预约的短剧已上线"

/** 本地短剧预约 / 集数基线记录；仅存在本机 SharedPreferences，不上传服务器。 */
data class ShortDramaReservation(
    val key: String,
    val title: String,
    val cover: String = "",
    val sourceLabel: String = "",
    /** 预约时的基准集数；再次看到更大集数时判定为“已上线/有更新”。 */
    val episodeCount: Int = 0,
    val reservedAt: Long = 0L,
    val latestEpisodeCount: Int = episodeCount,
    val released: Boolean = false,
    val releasedAt: Long = 0L,
    val notified: Boolean = false,
)

data class ShortDramaReservationToggle(val reserved: Boolean)

data class ShortDramaReleaseCheck(
    val reservation: ShortDramaReservation? = null,
    val newlyReleased: Boolean = false,
)

internal fun normalizeShortDramaTitle(title: String): String =
    title.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

internal fun shortDramaEpisodeCount(lines: List<VideoCmsLine>): Int =
    lines.maxOfOrNull { it.episodes.size } ?: 0

/** 按剧名稳定分配通知 id（4320–5343），多部预约剧上线时不会互相覆盖。 */
internal fun shortDramaNotificationId(title: String): Int =
    4320 + (normalizeShortDramaTitle(title).hashCode() and 0x3FF)

/**
 * R83（参考版 短剧预约/上线提醒）：
 * 以片名为 key 保存本地预约，记录预约时最大单线路集数；后续在详情弹窗或竖屏页再次
 * 看到更大集数时标记 released 并在有通知权限时发一条本地通知。无通知权限时不炸，
 * 应用内仍显示“N 部预约的短剧已上线”和“已上线，共 N 集”。
 */
object ShortDramaReservations {
    private const val PREFS = "qf_short_drama_reservations_v1"
    private const val KEY_ITEMS = "items"
    private const val MAX_ITEMS = 60
    internal const val CHANNEL_ID = "short_drama_updates"
    private const val NOTIFICATION_TITLE = "短剧更新"

    fun list(context: Context): List<ShortDramaReservation> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<ShortDramaReservation>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val key = obj.optString("key").trim()
            val title = obj.optString("title").trim()
            if (key.isBlank() || title.isBlank()) continue
            val episodeCount = obj.optInt("episodeCount", 0).coerceAtLeast(0)
            out += ShortDramaReservation(
                key = key,
                title = title.take(120),
                cover = obj.optString("cover").take(2048),
                sourceLabel = obj.optString("sourceLabel").take(80),
                episodeCount = episodeCount,
                reservedAt = obj.optLong("reservedAt", 0L),
                latestEpisodeCount = obj.optInt("latestEpisodeCount", episodeCount).coerceAtLeast(episodeCount),
                released = obj.optBoolean("released", false),
                releasedAt = obj.optLong("releasedAt", 0L),
                notified = obj.optBoolean("notified", false),
            )
        }
        return out.sortedByDescending { it.reservedAt }
    }

    fun find(context: Context, title: String): ShortDramaReservation? {
        val key = normalizeShortDramaTitle(title)
        if (key.isBlank()) return null
        return list(context).firstOrNull { it.key == key }
    }

    fun isReserved(context: Context, title: String): Boolean = find(context, title) != null

    fun toggle(
        context: Context,
        title: String,
        cover: String = "",
        sourceLabel: String = "",
        episodeCount: Int = 0,
    ): ShortDramaReservationToggle {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank()) return ShortDramaReservationToggle(false)
        val key = normalizeShortDramaTitle(cleanTitle)
        val items = list(context)
        if (items.any { it.key == key }) {
            save(context, items.filterNot { it.key == key })
            cancelNotification(context, key)
            return ShortDramaReservationToggle(false)
        }
        val count = episodeCount.coerceAtLeast(0)
        val record = ShortDramaReservation(
            key = key,
            title = cleanTitle,
            cover = cover.take(2048),
            sourceLabel = sourceLabel.take(80),
            episodeCount = count,
            reservedAt = System.currentTimeMillis(),
            latestEpisodeCount = count,
            released = false,
            releasedAt = 0L,
            notified = false,
        )
        save(context, (listOf(record) + items).take(MAX_ITEMS))
        return ShortDramaReservationToggle(true)
    }

    /**
     * 再次看到某预约剧集时调用：当前集数大于预约基线则标记已上线并尝试通知。
     * 返回最新记录与是否本次新触发（便于 UI 决定是否刷新横幅）。
     */
    fun checkAndMarkReleased(context: Context, title: String, episodeCount: Int): ShortDramaReleaseCheck {
        val key = normalizeShortDramaTitle(title)
        if (key.isBlank()) return ShortDramaReleaseCheck()
        val items = list(context)
        val index = items.indexOfFirst { it.key == key }
        if (index < 0) return ShortDramaReleaseCheck()
        val old = items[index]
        val current = episodeCount.coerceAtLeast(0)
        if (current <= old.episodeCount) return ShortDramaReleaseCheck(old, false)
        val updated = old.copy(
            episodeCount = current,
            latestEpisodeCount = current,
            released = true,
            releasedAt = System.currentTimeMillis(),
            notified = false,
        )
        val next = items.toMutableList().also { it[index] = updated }
        save(context, next)
        val sent = notifyReleased(context.applicationContext, updated)
        val finalRecord = if (sent) updated.copy(notified = true) else updated
        if (sent) {
            val after = list(context).toMutableList()
            val i = after.indexOfFirst { it.key == key }
            if (i >= 0) {
                after[i] = finalRecord
                save(context, after)
            }
        }
        return ShortDramaReleaseCheck(finalRecord, true)
    }

    /** 用户查看已上线提醒后清掉 released 标记；保留基线，下一次集数增长仍会再触发。 */
    fun markSeen(context: Context, title: String): ShortDramaReservation? {
        val key = normalizeShortDramaTitle(title)
        if (key.isBlank()) return null
        val items = list(context)
        val index = items.indexOfFirst { it.key == key }
        if (index < 0) return null
        val updated = items[index].copy(released = false, notified = true)
        val next = items.toMutableList().also { it[index] = updated }
        save(context, next)
        cancelNotification(context, key)
        return updated
    }

    /** 一次性确认所有已上线提醒；仍保留预约与集数基线，后续再增长会重新提醒。 */
    fun markAllSeen(context: Context) {
        val items = list(context)
        if (items.none { it.released }) return
        items.filter { it.released }.forEach { cancelNotification(context, it.key) }
        save(context, items.map { if (it.released) it.copy(released = false, notified = true) else it })
    }

    fun released(context: Context): List<ShortDramaReservation> =
        list(context).filter { it.released }.sortedByDescending { it.releasedAt }

    fun releasedCount(context: Context): Int = released(context).size

    private fun save(context: Context, items: List<ShortDramaReservation>) {
        val array = JSONArray()
        items.take(MAX_ITEMS).forEach { item ->
            array.put(
                JSONObject()
                    .put("key", item.key)
                    .put("title", item.title)
                    .put("cover", item.cover)
                    .put("sourceLabel", item.sourceLabel)
                    .put("episodeCount", item.episodeCount)
                    .put("reservedAt", item.reservedAt)
                    .put("latestEpisodeCount", item.latestEpisodeCount)
                    .put("released", item.released)
                    .put("releasedAt", item.releasedAt)
                    .put("notified", item.notified)
            )
        }
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ITEMS, array.toString())
                .apply()
        }
    }

    private fun notifyReleased(context: Context, reservation: ShortDramaReservation): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val notificationId = shortDramaNotificationId(reservation.title)
        val text = "《${reservation.title}》" + shortDramaReleaseCountText(reservation.latestEpisodeCount)
        return runCatching {
            ensureChannel(manager)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(NOTIFICATION_TITLE)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }.isSuccess
    }

    private fun cancelNotification(context: Context, title: String) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(shortDramaNotificationId(title))
        }
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < 26) return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, SHORT_DRAMA_UPDATE_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = SHORT_DRAMA_UPDATE_CHANNEL_DESC
            }
        )
    }
}
