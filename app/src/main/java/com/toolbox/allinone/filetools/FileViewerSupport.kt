package com.toolbox.allinone.filetools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.InputStream
import java.security.MessageDigest

object FileViewerSupport {
    private const val PREFS = "file_tools_prefs"
    private const val LEGACY_PREFS = "file_center_prefs"

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun legacyPrefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)

    private const val FAVORITE_KEY = "favorite_files"
    private const val RECENT_KEY = "recent_files"

    fun isFavorite(context: Context, uri: Uri): Boolean = prefs(context)
        .getStringSet(FAVORITE_KEY, null)
        ?.contains(uri.toString())
        ?: legacyPrefs(context).getStringSet(FAVORITE_KEY, emptySet()).orEmpty().contains(uri.toString())

    fun toggleFavorite(context: Context, uri: Uri): Boolean {
        val prefs = prefs(context)
        val values = prefs.getStringSet(FAVORITE_KEY, emptySet()).orEmpty().toMutableSet()
        val added = values.add(uri.toString())
        if (!added) values.remove(uri.toString())
        prefs.edit().putStringSet(FAVORITE_KEY, values).apply()
        return added
    }

    fun addRecent(context: Context, uri: Uri, name: String) {
        val prefs = prefs(context)
        val raw = prefs.getString(RECENT_KEY, "").orEmpty()
        val value = uri.toString() + "|" + name.replace("\n", " ")
        val existing = raw.split("\n").filter { it.isNotBlank() }
            .filterNot { it.startsWith(uri.toString() + "|") }
            .toMutableList()
        existing.add(0, value)
        prefs.edit().putString(RECENT_KEY, existing.take(8).joinToString("\n")).apply()
    }


    fun recent(context: Context, limit: Int = 8): List<Pair<Uri, String>> {
        val raw = prefs(context).getString(RECENT_KEY, null)
            ?: legacyPrefs(context).getString(RECENT_KEY, "").orEmpty()
        return raw.split("\n")
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val index = line.indexOf('|')
                if (index <= 0) return@mapNotNull null
                val uri = runCatching { Uri.parse(line.substring(0, index)) }.getOrNull() ?: return@mapNotNull null
                uri to line.substring(index + 1)
            }
            .distinctBy { it.first.toString() }
            .take(limit.coerceAtLeast(0))
    }

    fun removeRecent(context: Context, uri: Uri) {
        val prefs = prefs(context)
        val values = prefs.getString(RECENT_KEY, "").orEmpty().split("\n")
            .filter { it.isNotBlank() && !it.startsWith(uri.toString() + "|") }
        prefs.edit().putString(RECENT_KEY, values.joinToString("\n")).apply()
    }

    fun clearRecent(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(RECENT_KEY).apply()
    }

    fun sha256(context: Context, uri: Uri): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { input: InputStream ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        } ?: return null
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun shareFile(context: Context, file: FileDescriptor) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = file.mimeType.ifBlank { "application/octet-stream" }
                putExtra(Intent.EXTRA_STREAM, file.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享文件"))
        }.onFailure {
            Toast.makeText(context, "系统暂不支持分享此文件", Toast.LENGTH_SHORT).show()
        }
    }

    fun openExternal(context: Context, uri: Uri, mime: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "没有可打开此类型文件的应用", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyText(context: Context, label: String, value: String): Boolean {
        if (value.isBlank()) return false
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        manager.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
        return true
    }

    fun suggestName(file: FileDescriptor, ext: String): String {
        val base = file.name.substringBeforeLast('.', file.name).ifBlank { "converted" }
        return "$base.$ext"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "大小未知"
        if (bytes < 1024) return "$bytes B"
        if (bytes < 1024 * 1024) return "${bytes / 1024} KB"
        if (bytes < 1024 * 1024 * 1024) return "${bytes / (1024 * 1024)} MB"
        return String.format(java.util.Locale.getDefault(), "%.1f GB", bytes.toDouble() / (1024 * 1024 * 1024))
    }
}
