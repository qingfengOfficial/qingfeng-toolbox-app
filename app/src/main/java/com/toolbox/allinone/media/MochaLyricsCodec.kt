package com.toolbox.allinone.media

import com.mocharealm.accompanist.lyrics.core.model.ISyncedLine
import com.mocharealm.accompanist.lyrics.core.model.SyncedLyrics
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine
import com.mocharealm.accompanist.lyrics.core.model.synced.SyncedLine
import com.mocharealm.accompanist.lyrics.core.parser.AutoParser

/**
 * R77 / 开源清单 #44：mocharealm Accompanist Lyrics Core 0.4.5 适配。
 * 将上游 AutoParser（TTML / Lyricify 音节 / 增强 LRC / Kugou KRC）输出映射为工程既有的
 * LyricLine / LyricWord，供 LyricParser.parseAny 回退与歌词工坊预览共用。
 */
object MochaLyricsCodec {
    private val parser = AutoParser()

    fun parseSynced(content: String): SyncedLyrics = parser.parse(content)

    fun toLyricLines(content: String): List<LyricLine> = toLyricLines(parseSynced(content))

    fun toLyricLines(synced: SyncedLyrics): List<LyricLine> {
        return synced.lines.mapNotNull { line -> convertLine(line) }
            .sortedBy { it.timeMs }
    }

    private fun convertLine(line: ISyncedLine): LyricLine? {
        return when (line) {
            is KaraokeLine -> {
                val words = line.syllables.map { syllable ->
                    LyricWord(
                        startMs = syllable.start.toLong(),
                        durationMs = (syllable.end - syllable.start).coerceAtLeast(0).toLong(),
                        text = syllable.content,
                    )
                }
                val text = line.syllables.joinToString("") { it.content }.ifBlank { null } ?: return null
                val end = line.end.toLong()
                val start = line.start.toLong()
                LyricLine(
                    timeMs = start,
                    text = text,
                    words = words,
                    durationMs = (end - start).coerceAtLeast(0L),
                    translation = line.translation,
                    romanization = line.phonetic,
                    timingIsPrecise = words.isNotEmpty(),
                )
            }
            is SyncedLine -> {
                if (line.content.isBlank()) null
                else LyricLine(
                    timeMs = line.start.toLong(),
                    text = line.content,
                    durationMs = (line.end - line.start).takeIf { it > 0 }?.toLong(),
                    translation = line.translation,
                )
            }
            else -> null
        }
    }
}
