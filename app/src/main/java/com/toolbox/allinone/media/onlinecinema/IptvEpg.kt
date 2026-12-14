package com.toolbox.allinone.media.onlinecinema

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class EpgProgram(
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val description: String = "",
)

data class EpgChannel(
    val id: String,
    val name: String,
    val programs: List<EpgProgram> = emptyList(),
)

/**
 * Minimal XMLTV reader for user-supplied EPG endpoints.
 * It never executes scripts and never follows redirects at the HTTP layer; the
 * repository fetch helper already applies byte/time limits and HTTP(S) checks.
 */
object IptvEpg {
    private const val MAX_CHANNELS = 1000
    private const val MAX_PROGRAMS = 30_000
    private const val MAX_PROGRAMS_PER_CHANNEL = 1_000

    fun parse(xml: String): List<EpgChannel> {
        if (xml.isBlank()) return emptyList()
        val doc = runCatching { Jsoup.parse(xml, "", Parser.xmlParser()) }.getOrNull() ?: return emptyList()
        val names = LinkedHashMap<String, String>()
        doc.select("channel").take(MAX_CHANNELS).forEach { element ->
            val id = element.attr("id").trim().take(160)
            if (id.isBlank()) return@forEach
            val display = element.select("display-name").firstOrNull()?.text()?.trim().orEmpty()
            names[id] = display.takeIf { it.isNotBlank() } ?: id
        }

        val programs = LinkedHashMap<String, MutableList<EpgProgram>>()
        var total = 0
        doc.select("programme").forEach { element ->
            if (total >= MAX_PROGRAMS) return@forEach
            val channelId = element.attr("channel").trim().take(160)
            if (channelId.isBlank()) return@forEach
            val start = parseXmltvTime(element.attr("start"))
            if (start <= 0L) return@forEach
            val stop = parseXmltvTime(element.attr("stop")).takeIf { it > start } ?: (start + 30 * 60_000L)
            val title = element.select("title").firstOrNull()?.text()?.trim().orEmpty().take(180)
            if (title.isBlank()) return@forEach
            val description = element.select("desc").firstOrNull()?.text()?.trim().orEmpty().take(500)
            val list = programs.getOrPut(channelId) { ArrayList() }
            if (list.size >= MAX_PROGRAMS_PER_CHANNEL) return@forEach
            list += EpgProgram(startMs = start, endMs = stop, title = title, description = description)
            total++
        }

        val ids = LinkedHashSet<String>().apply {
            addAll(names.keys)
            addAll(programs.keys)
        }.take(MAX_CHANNELS)
        return ids.map { id ->
            EpgChannel(
                id = id,
                name = names[id] ?: id,
                programs = programs[id].orEmpty().sortedBy { it.startMs },
            )
        }
    }

    fun normalizeKey(value: String): String =
        value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    /** XMLTV times are `yyyyMMddHHmmss +0800`; values without an offset use the device timezone. */
    fun parseXmltvTime(value: String): Long {
        val text = value.trim().replace(Regex("\\s+"), " ")
        if (text.length < 14) return 0L
        val base = text.take(14)
        val rest = text.drop(14).trim()
        val patterns = if (rest.isBlank()) {
            listOf("yyyyMMddHHmmss")
        } else {
            listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss XX", "yyyyMMddHHmmss XXX")
        }
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getDefault()
                }.parse(if (rest.isBlank()) base else "$base $rest")
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return 0L
    }
}
