package com.toolbox.allinone.texttools

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

data class HanziStrokeData(
    val char: String,
    val strokes: List<String>,
    val medians: List<List<Pair<Float, Float>>>,
    val fromRemote: Boolean = false,
)

/**
 * R75：hanzi-writer-data（Arphic Public License）数据加载。
 * 内置 3500 常用字笔顺包 assets/hanzi/strokes_3500.zip（来自 chanind/hanzi-writer-data），
 * 非常用字按需从上游 raw.githubusercontent.com 拉取并缓存到应用私有目录。
 */
class HanziStrokeRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "hanzi")
    private val zipFile = File(dir, "strokes_3500.zip")
    private val extraDir = File(dir, "extra")
    private val markerFile = File(dir, "version")
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Synchronized
    private fun ensureZip() {
        dir.mkdirs()
        extraDir.mkdirs()
        val markerOk = runCatching { markerFile.readText() }.getOrNull() == ZIP_VERSION
        if (!zipFile.exists() || zipFile.length() < 4_000_000L || !markerOk) {
            val tmp = File(dir, "strokes_3500.zip.tmp")
            appContext.assets.open("hanzi/strokes_3500.zip").use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            }
            if (zipFile.exists()) zipFile.delete()
            if (!tmp.renameTo(zipFile)) {
                tmp.copyTo(zipFile, overwrite = true)
                tmp.delete()
            }
            markerFile.writeText(ZIP_VERSION)
        }
    }

    suspend fun load(char: String): Result<HanziStrokeData> = runCatching {
        val c = char.trim().take(1)
        require(c.isNotBlank()) { "请输入一个汉字" }
        ensureZip()
        // 已在线补过的字优先读缓存
        val extra = File(extraDir, "$c.json")
        if (extra.exists()) return@runCatching parse(c, extra.readText(), fromRemote = true)
        val local = runCatching {
            ZipFile(zipFile, Charsets.UTF_8).use { zip ->
                val entry = zip.getEntry("$c.json") ?: zip.getEntry("data/$c.json") ?: return@use null
                zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }.getOrNull()
        if (!local.isNullOrBlank()) return@runCatching parse(c, local, fromRemote = false)
        // 非常用字：从 hanzi-writer-data 上游按需获取
        val url = "https://raw.githubusercontent.com/chanind/hanzi-writer-data/master/data/$c.json"
        val request = Request.Builder().url(url).header("User-Agent", "QingfengToolbox/2.6").build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) error("上游暂无「$c」的笔顺数据（HTTP ${resp.code}）")
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) error("上游返回了空的笔顺数据")
            extra.writeText(body)
            parse(c, body, fromRemote = true)
        }
    }

    private fun parse(char: String, json: String, fromRemote: Boolean): HanziStrokeData {
        val root = JSONObject(json)
        val strokesArr = root.optJSONArray("strokes") ?: JSONArray()
        val strokes = buildList {
            for (i in 0 until strokesArr.length()) add(strokesArr.optString(i))
        }
        val mediansArr = root.optJSONArray("medians") ?: JSONArray()
        val medians = buildList {
            for (i in 0 until mediansArr.length()) {
                val line = mediansArr.optJSONArray(i) ?: continue
                val pts = buildList {
                    for (j in 0 until line.length()) {
                        val p = line.optJSONArray(j) ?: continue
                        if (p.length() >= 2) add(p.optDouble(0).toFloat() to p.optDouble(1).toFloat())
                    }
                }
                add(pts)
            }
        }
        if (strokes.isEmpty()) error("「$char」没有笔画数据")
        return HanziStrokeData(char, strokes, medians, fromRemote)
    }

    companion object {
        const val ZIP_VERSION = "r75-common3500-1"
    }
}
