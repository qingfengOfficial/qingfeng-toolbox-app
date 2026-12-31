package com.toolbox.allinone.texttools

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.util.zip.GZIPInputStream

data class EnEntry(
    val word: String,
    val phonetic: String,
    val translation: String,
    val definition: String,
    val tag: String,
    val exchange: String,
)

data class HanziEntry(
    val word: String,
    val pinyin: String,
    val radicals: String,
    val strokes: String,
    val explanation: String,
    val more: String,
)

data class CiEntry(val word: String, val pinyin: String, val explanation: String)
data class IdiomEntry(val word: String, val pinyin: String, val explanation: String, val example: String, val derivation: String)
data class XhyEntry(val riddle: String, val answer: String)

data class DictionaryStats(val en: Int, val hanzi: Int, val ci: Int, val idiom: Int, val xhy: Int) {
    val total: Int get() = en + hanzi + ci + idiom + xhy
}

data class DictionaryResults(
    val query: String,
    val en: List<EnEntry> = emptyList(),
    val hanzi: List<HanziEntry> = emptyList(),
    val ci: List<CiEntry> = emptyList(),
    val idioms: List<IdiomEntry> = emptyList(),
    val xhy: List<XhyEntry> = emptyList(),
) {
    val count: Int get() = en.size + hanzi.size + ci.size + idioms.size + xhy.size
}

enum class DictionaryMode(val label: String) {
    ALL("全部"), EN("英汉"), HANZI("汉字"), CI("词语"), IDIOM("成语"), XHY("歇后语")
}

/**
 * R75：离线词典数据库访问层。
 * 数据由 ECDICT / chinese-xinhua / chinese-dictionary 上游数据集整理为 SQLite（见 assets/dict/README.txt），
 * 首次打开时把 gzip 资源解压到应用私有目录后只读查询。
 */
class DictionaryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "dict")
    private val dbFile = File(dir, "offline_dict.db")
    private val markerFile = File(dir, "version")
    @Volatile
    private var db: SQLiteDatabase? = null

    @Synchronized
    fun ensureReady(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        dir.mkdirs()
        val markerOk = runCatching { markerFile.readText() }.getOrNull() == DB_VERSION
        if (!dbFile.exists() || dbFile.length() < 10_000_000L || !markerOk) {
            val tmp = File(dir, "offline_dict.db.tmp")
            appContext.assets.open("dict/offline_dict.db.gz").use { input ->
                GZIPInputStream(input).use { gz ->
                    tmp.outputStream().use { out -> gz.copyTo(out) }
                }
            }
            if (dbFile.exists()) dbFile.delete()
            if (!tmp.renameTo(dbFile)) {
                tmp.copyTo(dbFile, overwrite = true)
                tmp.delete()
            }
            markerFile.writeText(DB_VERSION)
        }
        return SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        ).also { db = it }
    }

    fun stats(): DictionaryStats {
        val d = ensureReady()
        return DictionaryStats(
            en = count(d, "en"),
            hanzi = count(d, "hanzi"),
            ci = count(d, "ci"),
            idiom = count(d, "idiom"),
            xhy = count(d, "xiehouyu"),
        )
    }

    private fun count(d: SQLiteDatabase, table: String): Int =
        d.rawQuery("SELECT COUNT(*) FROM $table", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun search(rawQuery: String, mode: DictionaryMode): DictionaryResults {
        val q = rawQuery.trim()
        if (q.isEmpty()) return DictionaryResults(q)
        val d = ensureReady()
        val wantEn = mode == DictionaryMode.ALL || mode == DictionaryMode.EN
        val wantHanzi = mode == DictionaryMode.ALL || mode == DictionaryMode.HANZI
        val wantCi = mode == DictionaryMode.ALL || mode == DictionaryMode.CI
        val wantIdiom = mode == DictionaryMode.ALL || mode == DictionaryMode.IDIOM
        val wantXhy = mode == DictionaryMode.ALL || mode == DictionaryMode.XHY
        val limit = if (mode == DictionaryMode.ALL) 12 else 40
        val results = DictionaryResults(
            query = q,
            en = if (wantEn) searchEn(d, q, limit) else emptyList(),
            hanzi = if (wantHanzi) searchHanzi(d, q, limit) else emptyList(),
            ci = if (wantCi) searchCi(d, q, limit) else emptyList(),
            idioms = if (wantIdiom) searchIdiom(d, q, limit) else emptyList(),
            xhy = if (wantXhy) searchXhy(d, q, limit) else emptyList(),
        )
        return results
    }

    /** 供笔顺页展示拼音/释义使用；找不到返回 null。 */
    fun findHanzi(char: String): HanziEntry? {
        if (char.isBlank()) return null
        return searchHanzi(ensureReady(), char.trim().take(1), 1).firstOrNull()
    }

    private fun searchEn(d: SQLiteDatabase, q: String, limit: Int): List<EnEntry> {
        val like = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val sql = """
            SELECT word, phonetic, translation, definition, tag, exchange
            FROM en WHERE word LIKE ? ESCAPE '\'
            ORDER BY CASE WHEN lower(word) = lower(?) THEN 0 ELSE 1 END, length(word), word
            LIMIT $limit
        """.trimIndent()
        return d.rawQuery(sql, arrayOf(like, q)).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(EnEntry(c.str(0), c.str(1), c.str(2), c.str(3), c.str(4), c.str(5)))
                }
            }
        }
    }

    private fun searchHanzi(d: SQLiteDatabase, q: String, limit: Int): List<HanziEntry> {
        val exact = q.length == 1
        val sql = if (exact) {
            "SELECT word, pinyin, radicals, strokes, explanation, more FROM hanzi WHERE word = ? LIMIT 1"
        } else {
            // 主键 BINARY 排序范围扫描（q <= word < q+U+FFFF）等价前缀匹配，比 LIKE 全表扫描快一个量级
            "SELECT word, pinyin, radicals, strokes, explanation, more FROM hanzi WHERE word >= ? AND word < ? ORDER BY length(word), word LIMIT $limit"
        }
        val args = if (exact) arrayOf(q) else arrayOf(q, q + "\uFFFF")
        return d.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(HanziEntry(c.str(0), c.str(1), c.str(2), c.str(3), c.str(4), c.str(5)))
                }
            }
        }
    }

    private fun searchCi(d: SQLiteDatabase, q: String, limit: Int): List<CiEntry> {
        // 词表 30.4 万条：用主键范围扫描做前缀查询（q <= word < q+U+FFFF），避免 LIKE 全表扫描
        val sql = "SELECT word, pinyin, explanation FROM ci WHERE word >= ? AND word < ? ORDER BY CASE WHEN word = ? THEN 0 ELSE 1 END, length(word), word LIMIT $limit"
        return d.rawQuery(sql, arrayOf(q, q + "\uFFFF", q)).use { c ->
            buildList { while (c.moveToNext()) add(CiEntry(c.str(0), c.str(1), c.str(2))) }
        }
    }

    private fun searchIdiom(d: SQLiteDatabase, q: String, limit: Int): List<IdiomEntry> {
        val sql = "SELECT word, pinyin, explanation, example, derivation FROM idiom WHERE word >= ? AND word < ? ORDER BY CASE WHEN word = ? THEN 0 ELSE 1 END, length(word), word LIMIT $limit"
        return d.rawQuery(sql, arrayOf(q, q + "\uFFFF", q)).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(IdiomEntry(c.str(0), c.str(1), c.str(2), c.str(3), c.str(4)))
                }
            }
        }
    }

    private fun searchXhy(d: SQLiteDatabase, q: String, limit: Int): List<XhyEntry> {
        val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val sql = "SELECT riddle, answer FROM xiehouyu WHERE riddle LIKE ? ESCAPE '\\' OR answer LIKE ? ESCAPE '\\' ORDER BY length(riddle) LIMIT $limit"
        return d.rawQuery(sql, arrayOf(like, like)).use { c ->
            buildList { while (c.moveToNext()) add(XhyEntry(c.str(0), c.str(1))) }
        }
    }

    private fun Cursor.str(index: Int): String = if (isNull(index)) "" else getString(index) ?: ""

    fun close() {
        synchronized(this) {
            db?.close()
            db = null
        }
    }

    companion object {
        const val DB_VERSION = "r75-2"
    }
}
