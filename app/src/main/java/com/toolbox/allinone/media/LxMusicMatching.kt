/*
 * Portions adapted from Lyrico MusicMatchUtils (Apache-2.0):
 * https://github.com/Replica0110/Lyrico
 * The Lyrico-derived text/segment scoring below was modified for LxSearchItem.
 * See THIRD_PARTY_NOTICES.md and licenses/Lyrico/Apache-2.0.txt.
 */
package com.toolbox.allinone.media

import java.text.Normalizer
import java.util.Locale

/**
 * 跨平台同曲匹配器。
 * 参考 LX Music Mobile 的 findMusic 设计（歌名、艺人、专辑、时长、版本标记联合判断），
 * 但使用独立 Kotlin 实现，避免只按歌名相似度误匹配同名歌曲。
 */
object LxMusicMatching {
    // ===== Lyrico MusicMatchUtils (Apache-2.0) 的 Kotlin 适配 =====
    // 上游：https://github.com/Replica0110/Lyrico
    // 只移植文本清洗、片段覆盖率与时长加权，数据模型改为 LxSearchItem；
    // 额外保留版本标记拒绝，避免把现场/伴奏/翻唱当成原曲取链。

    private val lyricoNoise = Regex(
        """[(\[（【《]?\s*(?:official\s*(?:video|audio|mv)|music\s*video|lyric[s]?\s*video|lyrics?|完整版|高清|无损|动态歌词|歌词版|instrumental|inst\.?|off\s*vocal|伴奏|纯音乐|live|现场版?|remix|remaster(?:ed)?|acoustic|cover|sped\s*up|slowed|nightcore|demo|edit|radio\s*edit|deluxe|bonus\s*track)\s*[)\]）】》]?""",
        RegexOption.IGNORE_CASE,
    )
    private val lyricoSegmentSplit = Regex(
        """\s*[-–—－/、,，&＆+×|｜]\s*|\s+_\s+|_-_|\s+(?:x|and|feat\.?|ft\.?|featuring|with)\s+""",
        RegexOption.IGNORE_CASE,
    )
    private val lyricoVersionMarkers = listOf(
        "instrumental", "inst", "off vocal", "karaoke", "伴奏", "纯音乐", "无人声", "消音", "去人声",
        "live", "concert", "现场", "演唱会", "巡演", "翻唱", "cover", "remix", "混音", "重混",
        "acoustic", "unplugged", "原声", "demo", "小样", "试听", "slowed", "spedup", "sped up", "nightcore",
        "钢琴", "吉他", "管弦乐", "小提琴", "piano", "guitar", "orchestra", "violin",
    )

    /** 与 Lyrico normalizeForMatch 对齐：去掉版本噪声、括号与标点，保留空格分词。 */
    private fun lyricoNormalize(value: String): String = value
        .replace(lyricoNoise, " ")
        .replace(Regex("""[【】\[\]（）()《》<>「」『』"'“”‘’\-–—~·・]"""), " ")
        .lowercase(Locale.ROOT)
        .replace('　', ' ')
        .replace(Regex("""[._/\\|,:;，。！？!?#&＆]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun lyricoCompact(value: String): String = lyricoNormalize(value).replace(" ", "")

    private fun lyricoSegments(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split(lyricoSegmentSplit)
            .map { lyricoNormalize(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun lyricoLevenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                current[j + 1] = if (a[i] == b[j]) previous[j]
                else minOf(previous[j + 1], current[j], previous[j]) + 1
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun lyricoLevenshteinSimilarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        return 1.0 - lyricoLevenshtein(a, b).toDouble() / maxOf(a.length, b.length)
    }

    private fun lyricoCharSimilarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val counts = HashMap<Int, Int>()
        a.codePoints().forEach { cp -> counts[cp] = (counts[cp] ?: 0) + 1 }
        var common = 0
        b.codePoints().forEach { cp ->
            val count = counts[cp] ?: 0
            if (count > 0) { common++; counts[cp] = count - 1 }
        }
        val total = a.codePointCount(0, a.length) + b.codePointCount(0, b.length)
        return if (total == 0) 1.0 else (2.0 * common / total).coerceIn(0.0, 1.0)
    }

    private fun lyricoContainsSimilarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val shorter = if (a.length <= b.length) a else b
        val longer = if (a.length <= b.length) b else a
        return if (longer.contains(shorter)) 0.80 + 0.20 * shorter.length / longer.length else 0.0
    }

    private fun lyricoTokenSimilarity(a: String, b: String): Double {
        val left = a.split(Regex("""\s+""")).filter { it.isNotBlank() }.toSet()
        val right = b.split(Regex("""\s+""")).filter { it.isNotBlank() }.toSet()
        if (left.isEmpty() && right.isEmpty()) return 1.0
        if (left.isEmpty() || right.isEmpty()) return 0.0
        return (2.0 * left.intersect(right).size / (left.size + right.size)).coerceIn(0.0, 1.0)
    }

    /** Lyrico smartSimilarity：短串偏编辑距离，长串偏字符残差，containment 兜底。 */
    fun similarityText(a: String?, b: String?): Double {
        if (a.isNullOrBlank() && b.isNullOrBlank()) return 1.0
        if (a.isNullOrBlank() || b.isNullOrBlank()) return 0.0
        val normA = lyricoNormalize(a)
        val normB = lyricoNormalize(b)
        if (normA == normB) return 1.0
        val compA = lyricoCompact(a)
        val compB = lyricoCompact(b)
        if (compA == compB) return 1.0
        val contains = lyricoContainsSimilarity(compA, compB)
        val chars = lyricoCharSimilarity(compA, compB)
        val lev = lyricoLevenshteinSimilarity(compA, compB)
        val dice = lyricoTokenSimilarity(normA, normB)
        val minLen = minOf(compA.length, compB.length)
        val blended = if (minLen <= 3) chars * 0.35 + lev * 0.45 + dice * 0.20
        else chars * 0.50 + lev * 0.30 + dice * 0.20
        return maxOf(contains, blended).coerceIn(0.0, 1.0)
    }

    private fun lyricoSegmentScore(local: List<String>, remoteTitle: String?, remoteArtist: String?): Double {
        if (local.isEmpty()) return 0.0
        val remote = buildList {
            addAll(lyricoSegments(remoteTitle))
            addAll(lyricoSegments(remoteArtist))
        }.filter { it.isNotBlank() }.distinct()
        if (remote.isEmpty()) return 0.0
        val localScores = local.map { a -> remote.maxOf { b -> similarityText(a, b) } }
        val remoteScores = remote.map { b -> local.maxOf { a -> similarityText(a, b) } }
        val localCoverage = localScores.count { it >= 0.75 }.toDouble() / localScores.size
        val strong = localScores.any { it >= 0.90 } || localCoverage >= 0.75
        val score = localScores.average() * 0.50 + remoteScores.average() * 0.25 + localCoverage * 0.25
        return if (strong) score.coerceIn(0.0, 1.0) else (score * 0.85).coerceIn(0.0, 1.0)
    }

    private fun lyricoDurationScore(a: Long, b: Long): Double? {
        if (a <= 0L || b <= 0L) return null
        val diff = kotlin.math.abs(a - b)
        return when {
            diff <= 1_500L -> 1.0
            diff <= 3_000L -> 0.85
            diff <= 5_000L -> 0.60
            diff <= 8_000L -> 0.30
            diff <= 12_000L -> 0.10
            else -> 0.0
        }
    }

    private fun hasMarker(title: String, marker: String): Boolean {
        val normalized = title.lowercase(Locale.ROOT)
        if (marker.any { it.code > 127 }) return normalized.contains(marker)
        return Regex("(?i)(^|[^a-z0-9])${Regex.escape(marker)}([^a-z0-9]|$)").containsMatchIn(normalized)
    }

    private fun lyricoVersionRejected(a: String, b: String): Boolean {
        val left = lyricoVersionMarkers.filter { hasMarker(a, it) }.toSet()
        val right = lyricoVersionMarkers.filter { hasMarker(b, it) }.toSet()
        // 任何一边带版本标记而另一边没有，或两边标记集合不同，都不当作同一录音。
        return left != right
    }

    /** 0..1 的同曲相似度；低于 0.55 基本可视为不同曲。 */
    fun similarity(target: LxMusicResolver.LxSearchItem, candidate: LxMusicResolver.LxSearchItem): Double {
        if (target.title.isBlank() || candidate.title.isBlank()) return 0.0
        if (lyricoVersionRejected(target.title, candidate.title)) return 0.0
        // 中文两字歌名极容易互相包含（晴天 / 晴天娃娃）；Lyrico 的 containment 对短串偏乐观，
        // 取链场景必须拒绝，否则会把不同歌当成同曲。
        val targetCompact = lyricoCompact(target.title)
        val candidateCompact = lyricoCompact(candidate.title)
        if (targetCompact != candidateCompact &&
            (targetCompact.contains(candidateCompact) || candidateCompact.contains(targetCompact)) &&
            minOf(targetCompact.length, candidateCompact.length) < 3
        ) return 0.0
        val local = (lyricoSegments(target.title) + lyricoSegments(target.artist)).distinct()
        if (local.isEmpty()) return 0.0
        val segment = lyricoSegmentScore(local, candidate.title, candidate.artist)
        val whole = similarityText(
            (listOf(target.title) + listOf(target.artist).filter { it.isNotBlank() }).joinToString(" "),
            (listOf(candidate.title) + listOf(candidate.artist).filter { it.isNotBlank() }).joinToString(" "),
        )
        val text = segment * 0.75 + whole * 0.25
        val duration = lyricoDurationScore(target.durationMs, candidate.durationMs)
        return (if (duration != null) text * 0.88 + duration * 0.12 else text).coerceIn(0.0, 1.0)
    }

    /** 按 Lyrico 综合分从候选里选同曲；rankIndex 只给已过文本阈值的候选极小加分。 */
    fun bestSimilarityMatch(
        target: LxMusicResolver.LxSearchItem,
        candidates: List<LxMusicResolver.LxSearchItem>,
        minScore: Double = 0.72,
    ): LxMusicResolver.LxSearchItem? = candidates
        .asSequence()
        .mapIndexed { index, candidate ->
            val base = similarity(target, candidate)
            val rankBonus = if (base >= 0.60) 0.06 / kotlin.math.sqrt((index + 1).toDouble()) else 0.0
            Triple(candidate, (base + rankBonus).coerceIn(0.0, 1.0), base)
        }
        .filter { it.third >= minScore }
        .maxWithOrNull(compareBy<Triple<LxMusicResolver.LxSearchItem, Double, Double>> { it.second }
            .thenByDescending { -kotlin.math.abs(target.durationMs - it.first.durationMs) })
        ?.first

    private val artistSeparators = Regex("[/&+,，、;；|]|\\b(?:feat\\.?|featuring|ft\\.?)\\b", RegexOption.IGNORE_CASE)
    private val versionMarkers = listOf(
        "instrumental", "karaoke", "伴奏", "纯音乐", "无人声", "消音", "去人声",
        "live", "concert", "现场", "演唱会", "巡演", "翻唱", "cover", "remix", "混音", "重混",
        "acoustic", "unplugged", "原声", "demo", "小样", "试听", "slowed", "spedup", "sped up", "nightcore",
        "钢琴", "吉他", "管弦乐", "小提琴", "piano", "guitar", "orchestra", "violin",
    )

    fun bestMatch(
        target: LxMusicResolver.LxSearchItem,
        candidates: List<LxMusicResolver.LxSearchItem>,
        maxScore: Int = 55,
    ): LxMusicResolver.LxSearchItem? = candidates
        .asSequence()
        .map { candidate -> candidate to score(target, candidate) }
        .filter { (_, score) -> score <= maxScore }
        .minWithOrNull(compareBy<Pair<LxMusicResolver.LxSearchItem, Int>> { it.second }
            .thenBy { durationDifferenceMs(target.durationMs, it.first.durationMs) })
        ?.first

    fun score(target: LxMusicResolver.LxSearchItem, candidate: LxMusicResolver.LxSearchItem): Int {
        val leftTitle = normalizeTitle(target.title)
        val rightTitle = normalizeTitle(candidate.title)
        if (leftTitle.isEmpty() || rightTitle.isEmpty()) return 10_000

        val titlePenalty = when {
            leftTitle == rightTitle -> 0
            minOf(leftTitle.length, rightTitle.length) >= 3 &&
                (leftTitle.contains(rightTitle) || rightTitle.contains(leftTitle)) -> 12
            lcsSimilarity(leftTitle, rightTitle) >= 0.78f -> 18
            else -> return 10_000
        }

        val versionPenalty = versionMismatch(target.title, candidate.title)
        if (versionPenalty >= 50) return 10_000

        val artistPenalty = artistPenalty(target.artist, candidate.artist)
        val albumPenalty = albumPenalty(target.album, candidate.album)
        val durationPenalty = durationPenalty(target.durationMs, candidate.durationMs)
        return titlePenalty + versionPenalty + artistPenalty + albumPenalty + durationPenalty
    }

    private fun normalizeTitle(value: String): String {
        val noFeature = Regex("\\s*(?:feat\\.?|featuring|ft\\.?)\\s+.*$", RegexOption.IGNORE_CASE).replace(value, "")
        return normalizeText(noFeature)
    }

    private fun normalizeText(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("[\\[\\]【】()（）{}<>《》]"), "")
        .replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun artistPenalty(a: String, b: String): Int {
        if (a.isBlank() && b.isBlank()) return 12
        if (a.isBlank() || b.isBlank()) return 18
        val left = splitArtists(a)
        val right = splitArtists(b)
        if (left == right || left.containsAll(right) || right.containsAll(left)) return 0
        val overlap = left.intersect(right).size.toFloat() / maxOf(left.size, right.size, 1)
        return when {
            overlap >= 0.5f -> 7
            left.any { l -> right.any { r -> l.contains(r) || r.contains(l) } } -> 12
            // 歌名相同但艺人完全不同，属于典型同名误匹配；拒绝而不是让时长/专辑分数掩盖。
            else -> 56
        }
    }

    private fun splitArtists(value: String): Set<String> = artistSeparators.split(value)
        .map(::normalizeText)
        .filter { it.isNotBlank() }
        .toSet()

    private fun albumPenalty(a: String, b: String): Int {
        if (a.isBlank() || b.isBlank()) return 0
        val left = normalizeText(a)
        val right = normalizeText(b)
        if (left == right) return 0
        if (left.isNotBlank() && right.isNotBlank() &&
            (left.contains(right) || right.contains(left)) && minOf(left.length, right.length) >= 3) return 4
        return 12
    }

    private fun durationPenalty(a: Long, b: Long): Int {
        if (a <= 0L || b <= 0L) return 8
        val seconds = kotlin.math.abs(a - b) / 1_000L
        return when {
            seconds <= 5 -> 0
            seconds <= 10 -> 4
            seconds <= 20 -> 10
            seconds <= 40 -> 18
            else -> 60
        }
    }

    private fun durationDifferenceMs(a: Long, b: Long): Long =
        if (a <= 0L || b <= 0L) Long.MAX_VALUE else kotlin.math.abs(a - b)

    private fun versionMismatch(a: String, b: String): Int {
        val left = versionMarkers.filter { containsVersionMarker(a, it) }.toSet()
        val right = versionMarkers.filter { containsVersionMarker(b, it) }.toSet()
        if (left == right) return 0
        // 两边一个是原版、另一个带现场/伴奏/混音等标签时，明确加重惩罚，防止静默切成不同录音版本。
        return if (left.isEmpty() || right.isEmpty()) 50 else 50
    }

    private fun containsVersionMarker(text: String, marker: String): Boolean {
        if (marker.any { it.code > 127 }) return text.contains(marker, ignoreCase = true)
        val pattern = Regex("(?i)(^|[^a-z0-9])${Regex.escape(marker)}([^a-z0-9]|$)")
        return pattern.containsMatchIn(text)
    }

    private fun lcsSimilarity(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        // 音乐标题很短；将长度限制在 128 字符，避免异常元数据触发大数组分配。
        val left = a.take(128)
        val right = b.take(128)
        var previous = IntArray(right.length + 1)
        for (i in left.indices) {
            val current = IntArray(right.length + 1)
            for (j in right.indices) {
                current[j + 1] = if (left[i] == right[j]) previous[j] + 1
                else maxOf(previous[j + 1], current[j])
            }
            previous = current
        }
        return previous[right.length].toFloat() / maxOf(left.length, right.length)
    }
}
