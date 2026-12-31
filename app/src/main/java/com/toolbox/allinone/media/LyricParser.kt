/*
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Portions of this lyric parsing and alignment implementation are adapted from
 * MeloX (https://github.com/youshen2/MeloX); copyright remains with the
 * respective upstream authors/contributors. Original reference files: MeloX/Core/Lyrics/LyricParser.swift,
 * LyricModels.swift and LyricVocalDurationEstimator.swift.
 * This Kotlin adaptation is intended for the Android playback host; platform-
 * specific SwiftUI, AVFoundation and Apple system integrations are not included.
 */
package com.toolbox.allinone.media

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Timed lyric segment. YRC/QRC timestamps are absolute track positions in ms,
 * not offsets relative to their parent line.
 */
data class LyricWord(
    val startMs: Long,
    val durationMs: Long,
    val text: String,
)

/**
 * A line can carry line-synchronized or word-synchronized timing, duration,
 * translation and romanization. Defaults preserve existing call sites.
 */
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val durationMs: Long? = null,
    val translation: String? = null,
    val romanization: String? = null,
    val romanizationWords: List<LyricWord> = emptyList(),
    val timingIsPrecise: Boolean = words.isNotEmpty() || durationMs != null,
) {
    val hasTranslation: Boolean get() = !translation.isNullOrBlank()
    val hasRomanization: Boolean get() = !romanization.isNullOrBlank()
}

/**
 * Android adaptation of MeloX's LRC/YRC parser and secondary-track alignment.
 * Keeps the original simple parse()/parseYrc() entry points and adds parseMerged()
 * for the complete lyric payload returned by the music API.
 */
object LyricParser {
    private val lrcTimestampRegex = Regex("""\[(\d+):(\d+(?:[.:]\d+)?)\]""")
    private val offsetRegex = Regex("""\[offset:\s*(-?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val yrcLineRegex = Regex("""^\[(\d+),(\d+)(?:,[^\]]*)?](.*)$""")
    // MeloX accepts both NetEase YRC (three fields) and QRC-like two-field spans.
    private val syllableRegex = Regex("""\((\d+),(\d+)(?:,[^)]*)?\)""")
    private val qrcLineRegex = Regex("""^\[(\d+),(\d+)(?:,[^\]]*)?](.*)$""")
    private val qrcSyllableRegex = Regex("""\((\d+),(\d+)(?:,[^)]*)?\)""")
    private val krcSyllableRegex = Regex("""<(\d+),(\d+)(?:,[^>]*)?>""")

    private const val SECONDARY_TOLERANCE_MS = 750L
    private const val TEXT_TRANSFER_WINDOW_MS = 5_000L
    private const val ROMANIZATION_TIMING_TOLERANCE_MS = 10L

    /** Parses LRC, including multiple timestamps, metadata tags and [offset:]. */
    fun parse(lrc: String): List<LyricLine> {
        if (lrc.isBlank()) return emptyList()
        val normalized = lrc.removePrefix("\uFEFF")
        val offsetMs = offsetRegex.findAll(normalized).lastOrNull()
            ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val parsed = mutableListOf<LyricLine>()

        normalized.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val matches = lrcTimestampRegex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            // As in MeloX, text begins after the final timestamp; earlier tags
            // are all alternate timestamps for the same lyric text.
            val textStart = matches.last().range.last + 1
            val text = line.substring(textStart).trim()
            if (text.isEmpty()) return@forEach

            matches.forEach matchLoop@{ match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@matchLoop
                val seconds = match.groupValues[2].replace(':', '.').toDoubleOrNull() ?: return@matchLoop
                if (seconds < 0.0 || seconds >= 60.0) return@matchLoop
                val timestamp = minutes * 60_000L + (seconds * 1_000.0).toLong() + offsetMs
                parsed += LyricLine(timestamp.coerceAtLeast(0L), text, timingIsPrecise = false)
            }
        }
        return inferLineDurations(parsed.sortedWith(compareBy<LyricLine> { it.timeMs }))
    }

    /**
     * 自动识别 LRC / YRC / QRC / KRC，并先解码 QRC/KRC 的加密外壳。
     * QRC 是“文字在前、时间戳在后”，YRC 是“时间戳在前、文字在后”，
     * 不能共用同一个 parseYrc()，否则 QRC 会把整行文字当成时间戳后的文本。
     */
    fun parseAny(raw: String): List<LyricLine> {
        val text = LyricCodec.decodeAuto(raw)
        if (text.isBlank()) return emptyList()
        val krc = krcSyllableRegex.containsMatchIn(text)
        val qrc = !krc && qrcSyllableRegex.containsMatchIn(text) &&
            text.lineSequence().any { line ->
                val header = qrcLineRegex.matchEntire(line.trim()) ?: return@any false
                !header.groupValues[3].trimStart().startsWith('(')
            }
        val parsed = when {
            krc -> parseKrc(text)
            qrc -> parseQrc(text)
            else -> parseYrc(text).ifEmpty { parse(text) }
        }
        // R77 / 开源组件 #44：既有 MeloX 适配未产出时回退到 mocharealm lyrics-core 0.4.5，
        // 额外覆盖 TTML、Lyricify 音节与部分增强 LRC；不改变既有成功路径。
        return parsed.ifEmpty { runCatching { MochaLyricsCodec.toLyricLines(text) }.getOrDefault(emptyList()) }
    }

    /** KRC: [lineStart,lineDuration]&lt;wordOffset,wordDuration,0&gt;text...；词偏移相对行首。 */
    fun parseKrc(krc: String): List<LyricLine> {
        if (krc.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        krc.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            val header = qrcLineRegex.matchEntire(line) ?: return@forEach
            val lineStart = header.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDuration = header.groupValues[2].toLongOrNull()?.coerceAtLeast(0L)
            val content = header.groupValues[3]
            val spans = krcSyllableRegex.findAll(content).toList()
            if (spans.isEmpty()) {
                val plain = content.trim()
                if (plain.isNotEmpty()) result += LyricLine(lineStart, plain, durationMs = lineDuration)
                return@forEach
            }
            val words = mutableListOf<LyricWord>()
            for ((index, span) in spans.withIndex()) {
                // KRC 与 YRC 一样是“时间戳在前、文字在后”，但 KRC 的 offset 相对行首。
                val textStart = span.range.last + 1
                val textEnd = spans.getOrNull(index + 1)?.range?.first ?: content.length
                if (textEnd < textStart) continue
                val wordText = content.substring(textStart, textEnd)
                if (wordText.isEmpty()) continue
                val offset = span.groupValues[1].toLongOrNull() ?: continue
                val duration = span.groupValues[2].toLongOrNull()?.coerceAtLeast(0L) ?: continue
                words += LyricWord(lineStart + offset, duration, wordText)
            }
            val plainText = words.joinToString("") { it.text }
                .ifBlank { content.replace(krcSyllableRegex, "").trim() }
            if (plainText.isNotBlank()) result += LyricLine(
                timeMs = lineStart,
                text = plainText,
                words = words,
                durationMs = lineDuration,
                timingIsPrecise = words.isNotEmpty(),
            )
        }
        return result.sortedBy { it.timeMs }
    }

    /** QRC: [lineStart,lineDuration]text(start,duration)text...；时间戳是绝对时间。 */
    fun parseQrc(qrc: String): List<LyricLine> {
        if (qrc.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        qrc.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            val header = qrcLineRegex.matchEntire(line) ?: return@forEach
            val lineStart = header.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDuration = header.groupValues[2].toLongOrNull()?.coerceAtLeast(0L)
            val content = header.groupValues[3]
            val spans = qrcSyllableRegex.findAll(content).toList()
            if (spans.isEmpty()) {
                val plain = content.trim()
                if (plain.isNotEmpty()) result += LyricLine(lineStart, plain, durationMs = lineDuration)
                return@forEach
            }
            val words = mutableListOf<LyricWord>()
            var cursor = 0
            for (span in spans) {
                val wordText = content.substring(cursor, span.range.first)
                cursor = span.range.last + 1
                if (wordText.isEmpty()) continue
                val start = span.groupValues[1].toLongOrNull() ?: continue
                val duration = span.groupValues[2].toLongOrNull()?.coerceAtLeast(0L) ?: continue
                words += LyricWord(start, duration, wordText)
            }
            val plainText = words.joinToString("") { it.text }
                .ifBlank { content.replace(qrcSyllableRegex, "").trim() }
            if (plainText.isNotBlank()) result += LyricLine(
                timeMs = lineStart,
                text = plainText,
                words = words,
                durationMs = lineDuration,
                timingIsPrecise = words.isNotEmpty(),
            )
        }
        return result.sortedBy { it.timeMs }
    }

    /**
     * Parses word-synchronized YRC. Word timestamps are kept absolute, matching
     * MeloX's LyricSyllable timeline; the player must compare them with the
     * absolute playback position (not playbackPosition - lineStart).
     */
    fun parseYrc(yrc: String): List<LyricLine> {
        if (yrc.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        yrc.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            if (line.startsWith('{')) {
                parseYrcCredits(line)?.let(result::add)
                return@forEach
            }

            val header = yrcLineRegex.matchEntire(line) ?: return@forEach
            val lineStart = header.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDuration = header.groupValues[2].toLongOrNull()?.coerceAtLeast(0L)
            val content = header.groupValues[3]
            val spans = syllableRegex.findAll(content).toList()
            if (spans.isEmpty()) {
                val text = content.trim()
                if (text.isNotEmpty()) result += LyricLine(
                    timeMs = lineStart,
                    text = text,
                    durationMs = lineDuration,
                    timingIsPrecise = lineDuration != null,
                )
                return@forEach
            }

            val words = spans.mapIndexedNotNull { index, span ->
                val start = span.groupValues[1].toLongOrNull() ?: return@mapIndexedNotNull null
                val duration = span.groupValues[2].toLongOrNull()?.coerceAtLeast(0L)
                    ?: return@mapIndexedNotNull null
                val textStart = span.range.last + 1
                val textEnd = spans.getOrNull(index + 1)?.range?.first ?: content.length
                if (textEnd < textStart) return@mapIndexedNotNull null
                val wordText = content.substring(textStart, textEnd)
                if (wordText.isEmpty()) return@mapIndexedNotNull null
                LyricWord(start, duration, wordText)
            }
            val text = words.joinToString(separator = "") { it.text }
                .ifBlank { content.replace(Regex("\\([^)]*\\)"), "").trim() }
            if (text.isNotBlank()) result += LyricLine(
                timeMs = lineStart,
                text = text,
                words = words,
                durationMs = lineDuration,
                timingIsPrecise = true,
            )
        }
        return result.sortedBy { it.timeMs }
    }

    /**
     * Combines original lyrics with translation and romanization tracks.
     * YRC is preferred for display, with LRC as a fallback/canonical alignment
     * track. Secondary lines are matched monotonically and never reused.
     */
    fun parseMerged(
        yrc: String,
        lrc: String,
        translatedYrc: String = "",
        translatedLrc: String = "",
        romanizedYrc: String = "",
        romanizedLrc: String = "",
    ): List<LyricLine> {
        val yrcLines = parseAny(yrc)
        val lrcLines = parseAny(lrc)
        val primary = (if (yrcLines.isNotEmpty()) yrcLines else lrcLines)
        if (primary.isEmpty()) return emptyList()

        val withTranslation = attachSecondaryTrack(
            primary = primary,
            canonicalLrc = lrcLines,
            secondaryYrc = translatedYrc,
            secondaryLrc = translatedLrc,
            translationTrack = true,
        )
        val withRomanization = attachSecondaryTrack(
            primary = withTranslation,
            canonicalLrc = lrcLines,
            secondaryYrc = romanizedYrc,
            secondaryLrc = romanizedLrc,
            translationTrack = false,
        )
        val timedRomanization = parseYrc(romanizedYrc)
            .filter { it.words.isNotEmpty() }
        if (timedRomanization.isEmpty()) return withRomanization
        return attachRomanizationTimings(timedRomanization, withRomanization)
    }

    /** Active line lookup using binary search; -1 means no active lyric yet. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
        var low = 0
        var high = lines.lastIndex
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }

    private fun attachSecondaryTrack(
        primary: List<LyricLine>,
        canonicalLrc: List<LyricLine>,
        secondaryYrc: String,
        secondaryLrc: String,
        translationTrack: Boolean,
    ): List<LyricLine> {
        val secondaryYrcLines = parseAny(secondaryYrc)
        val secondaryLines = if (secondaryYrcLines.isNotEmpty()) {
            secondaryYrcLines
        } else {
            parseAny(secondaryLrc.ifBlank { secondaryYrc })
        }
        if (secondaryLines.isEmpty()) return primary

        // Direct timestamp alignment works for matching YRC/YRC or LRC/LRC.
        var direct = attachNearest(primary, secondaryLines, translationTrack)

        // If the visible primary is YRC while the secondary is conventional
        // LRC, first annotate canonical original LRC, then transfer by normalized
        // original text and nearby timestamp as MeloX does. This handles minor
        // YRC-vs-LRC header drift without shifting translations onto neighbors.
        if (primary.any { it.words.isNotEmpty() } && canonicalLrc.isNotEmpty() && secondaryYrcLines.isEmpty()) {
            val annotatedLrc = attachNearest(canonicalLrc, secondaryLines, translationTrack)
            direct = transferSecondaryByOriginalText(
                sourceLines = annotatedLrc,
                targetLines = direct,
                translationTrack = translationTrack,
            )
        }
        return direct
    }

    private fun attachNearest(
        primary: List<LyricLine>,
        secondary: List<LyricLine>,
        translationTrack: Boolean,
    ): List<LyricLine> {
        if (primary.isEmpty() || secondary.isEmpty()) return primary
        val annotations = HashMap<Int, String>()
        var cursor = 0
        for (candidate in secondary) {
            while (cursor + 1 < primary.size &&
                abs(primary[cursor + 1].timeMs - candidate.timeMs) < abs(primary[cursor].timeMs - candidate.timeMs)
            ) cursor++
            val target = primary[cursor]
            val annotation = candidate.text.trim()
            if (abs(target.timeMs - candidate.timeMs) > SECONDARY_TOLERANCE_MS ||
                annotation.isEmpty() || annotation == target.text.trim() || annotations.containsKey(cursor)
            ) continue
            annotations[cursor] = annotation
        }
        return primary.mapIndexed { index, line ->
            val value = annotations[index]
            if (value == null) line else if (translationTrack) line.copy(translation = value)
            else line.copy(romanization = value)
        }
    }

    private fun transferSecondaryByOriginalText(
        sourceLines: List<LyricLine>,
        targetLines: List<LyricLine>,
        translationTrack: Boolean,
    ): List<LyricLine> {
        if (sourceLines.isEmpty() || targetLines.isEmpty()) return targetLines
        val attached = HashMap<Int, String>()
        var minimumTargetIndex = 0
        for (source in sourceLines) {
            val annotation = if (translationTrack) source.translation else source.romanization
            if (annotation.isNullOrBlank() || minimumTargetIndex >= targetLines.size) continue
            val normalizedSource = normalizeLyricText(source.text)
            val candidateRange = minimumTargetIndex until targetLines.size
            val textMatched = candidateRange.asSequence().filter { index ->
                val target = targetLines[index]
                normalizedSource.isNotEmpty() &&
                    normalizeLyricText(target.text) == normalizedSource &&
                    abs(target.timeMs - source.timeMs) <= TEXT_TRANSFER_WINDOW_MS
            }.minByOrNull { abs(targetLines[it].timeMs - source.timeMs) }
            val targetIndex = textMatched ?: candidateRange.asSequence().filter { index ->
                abs(targetLines[index].timeMs - source.timeMs) <= SECONDARY_TOLERANCE_MS
            }.minByOrNull { abs(targetLines[it].timeMs - source.timeMs) }
            if (targetIndex != null && !attached.containsKey(targetIndex)) {
                attached[targetIndex] = annotation
                minimumTargetIndex = targetIndex + 1
            }
        }
        return targetLines.mapIndexed { index, line ->
            val value = attached[index]
            if (value == null) line else if (translationTrack) {
                if (line.translation.isNullOrBlank()) line.copy(translation = value) else line
            } else {
                if (line.romanization.isNullOrBlank()) line.copy(romanization = value) else line
            }
        }
    }

    private fun attachRomanizationTimings(
        romanized: List<LyricLine>,
        primary: List<LyricLine>,
    ): List<LyricLine> {
        val mapped = HashMap<Int, LyricLine>()
        var cursor = 0
        for (romanLine in romanized) {
            while (cursor + 1 < primary.size &&
                abs(primary[cursor + 1].timeMs - romanLine.timeMs) < abs(primary[cursor].timeMs - romanLine.timeMs)
            ) cursor++
            if (abs(primary[cursor].timeMs - romanLine.timeMs) <= ROMANIZATION_TIMING_TOLERANCE_MS &&
                !mapped.containsKey(cursor)
            ) mapped[cursor] = romanLine
        }
        return primary.mapIndexed { index, line ->
            mapped[index]?.let { line.copy(romanizationWords = it.words) } ?: line
        }
    }

    private fun inferLineDurations(lines: List<LyricLine>): List<LyricLine> {
        if (lines.isEmpty()) return lines
        return lines.mapIndexed { index, line ->
            if (line.durationMs != null && line.durationMs > 0L) return@mapIndexed line
            val nextTime = lines.getOrNull(index + 1)?.timeMs
            val inferred = nextTime?.minus(line.timeMs)?.takeIf { it > 0L }
                ?: estimateLastLineDuration(line.text)
            line.copy(durationMs = inferred.coerceIn(1_000L, 12_000L), timingIsPrecise = false)
        }
    }

    private fun estimateLastLineDuration(text: String): Long {
        // MeloX's conservative vocal-tail estimate: visible chars * 0.32s,
        // clamped to 2..8 seconds. Used only for display of the final LRC line.
        val visibleCharacters = text.count { !it.isWhitespace() }
        return (visibleCharacters * 320L).coerceIn(2_000L, 8_000L)
    }

    private fun normalizeLyricText(text: String): String {
        val decomposed = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKD)
        return buildString(decomposed.length) {
            decomposed.lowercase(java.util.Locale.ROOT).forEach { character ->
                val type = Character.getType(character)
                val isCombiningMark = type == Character.NON_SPACING_MARK.toInt() ||
                    type == Character.COMBINING_SPACING_MARK.toInt() ||
                    type == Character.ENCLOSING_MARK.toInt()
                if (character.isLetterOrDigit() && !isCombiningMark) append(character)
            }
        }
    }

    private fun parseYrcCredits(line: String): LyricLine? = runCatching {
        val json = JSONObject(line)
        val timestamp = json.optLong("t", -1L)
        if (timestamp < 0L) return null
        val items = json.optJSONArray("c") ?: return null
        val text = buildString {
            for (index in 0 until items.length()) {
                append(items.optJSONObject(index)?.optString("tx").orEmpty())
            }
        }.trim()
        if (text.isEmpty()) return null
        LyricLine(timestamp, text, timingIsPrecise = false)
    }.getOrNull()
}
