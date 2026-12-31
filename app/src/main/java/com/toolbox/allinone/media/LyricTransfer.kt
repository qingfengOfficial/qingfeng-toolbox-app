package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LyricImportResult(
    val ok: Boolean,
    val text: String,
    val lineCount: Int,
)

/**
 * R81 / 参考版：歌词导出与导入校验的共享实现。
 *
 * - 导出：把解析后的 [LyricLine] 转为带 `[mm:ss.xx]` 时间戳的标准 LRC（时间轴按行、UTF-8 文本）。
 * - 导入：复用 [LyricCodec] 解码 QRC/KRC/XML，并用 [LyricParser.parseAny] 校验是否真的识别出歌词行；
 *   没有歌词行的文件不覆盖已有本地 lyrics 绑定，直接返回空结果供 UI 提示。
 * - SAF 读写均在 IO 线程执行，不申请存储权限；文件名只做安全字符替换，不改用户选择的目录。
 */
object LyricTransfer {
    const val EXPORT_EMPTY = "这首歌没有可导出的歌词"
    const val EXPORTED = "已导出歌词"
    const val EXPORT_FAILED = "导出歌词失败，请检查保存位置"
    const val IMPORT_EMPTY = "这个文件里没有认出歌词"
    const val IMPORTED = "已导入歌词"

    /** 把当前歌词转为标准 LRC；空列表或没有有效文字时返回空串。 */
    fun buildLrc(lines: List<LyricLine>): String {
        val exportable = lines.filter { it.text.isNotBlank() }
        if (exportable.isEmpty()) return ""
        val builder = StringBuilder()
        exportable.sortedBy { it.timeMs }.forEach { line ->
            val time = line.timeMs.coerceAtLeast(0L)
            val minutes = time / 60_000L
            val seconds = (time % 60_000L) / 1_000L
            val centis = (time % 1_000L) / 10L
            builder.append('[')
            builder.append(minutes.toString().padStart(2, '0'))
            builder.append(':')
            builder.append(seconds.toString().padStart(2, '0'))
            builder.append('.')
            builder.append(centis.toString().padStart(2, '0'))
            builder.append(']')
            builder.append(line.text.replace("\r", " ").replace("\n", " ").trim())
            builder.append('\n')
        }
        return builder.toString()
    }

    /** 校验任意歌词文件的字节：能解码且能识别出至少一行才通过。 */
    fun parseImport(bytes: ByteArray): LyricImportResult {
        if (bytes.isEmpty()) return LyricImportResult(false, "", 0)
        val text = runCatching { LyricCodec.decodeBytes(bytes) }.getOrNull()
            ?: return LyricImportResult(false, "", 0)
        if (text.isBlank()) return LyricImportResult(false, "", 0)
        val parsed = runCatching { LyricParser.parseAny(text) }.getOrDefault(emptyList())
        if (parsed.isEmpty()) return LyricImportResult(false, "", 0)
        return LyricImportResult(true, text, parsed.size)
    }

    /** 从 SAF Uri 读取并校验；读取失败或无法识别时统一返回 ok=false，不抛出异常。 */
    suspend fun readImport(context: Context, uri: Uri): LyricImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching LyricImportResult(false, "", 0)
            parseImport(bytes)
        }.getOrElse { LyricImportResult(false, "", 0) }
    }

    /** 写出 UTF-8 LRC；成功返回 true，URI 无输出流或写入异常返回 false。 */
    suspend fun writeExport(context: Context, uri: Uri, lrc: String): Boolean = withContext(Dispatchers.IO) {
        if (lrc.isBlank()) return@withContext false
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return@runCatching false
            stream.use { out ->
                out.write(lrc.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    /** 生成一段式安全文件名（保留中文）；空标题回退到 fallback。 */
    fun suggestedFileName(title: String, fallback: String = "lyrics"): String {
        val base = title.trim()
            .replace(Regex("""[\\/:*?"<>|\r\n\t]+"""), "_")
            .trim('.', ' ')
            .take(48)
            .ifBlank { fallback }
        return "$base.lrc"
    }
}