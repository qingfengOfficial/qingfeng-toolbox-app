package com.toolbox.allinone.lifetools

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.toolbox.allinone.clock.AlarmScheduler
import com.toolbox.allinone.data.repository.MemoRepository
import com.toolbox.allinone.ui.screens.MemoItem
import java.util.Calendar

object LifeToolActionKit {
    suspend fun saveToMemo(context: Context, title: String, content: String) {
        MemoRepository(context).saveAll(
            listOf(
                MemoItem(
                    id = System.currentTimeMillis(),
                    title = title,
                    content = content,
                    category = "生活工具"
                )
            )
        )
    }

    fun openCalendar(context: Context, title: String, at: Long? = null, durationMinutes: Int = 30): Boolean {
        val begin = at ?: (System.currentTimeMillis() + 86_400_000L)
        val end = begin + durationMinutes * 60_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun scheduleReminder(context: Context, title: String, at: Long?): Boolean {
        val trigger = at ?: Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        return AlarmScheduler.scheduleTemporary(context, title.hashCode().toLong(), trigger)
    }

    fun toggleFavorite(context: Context, toolId: String): Boolean {
        val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val current = prefs.getStringSet("life_tool_favorites", emptySet()).orEmpty().toMutableSet()
        val nowFavorite = if (current.contains(toolId)) {
            current.remove(toolId)
            false
        } else {
            current.add(toolId)
            true
        }
        prefs.edit().putStringSet("life_tool_favorites", current).apply()
        return nowFavorite
    }

    fun isFavorite(context: Context, toolId: String): Boolean =
        context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
            .getStringSet("life_tool_favorites", emptySet()).orEmpty().contains(toolId)
}
