package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri

/**
 * 手动把某首音频绑定到任意歌词文件（.lrc/.qrc/.krc，SAF 持久授权）。
 *
 * 同名歌词只能覆盖“歌词和音频在同一目录且同名”的情况；从网盘、下载目录或
 * 其它文件夹拿到的歌词往往对不上。参考 MeloX 的 local lyric binding，这里把
 * 绑定关系存到 SharedPreferences，播放时优先读手动绑定，再回退同名歌词。
 */
object MusicLyricBinding {
    private const val PREFS = "music_lyric_binding"
    private const val KEY_PREFIX = "lyric:"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(audioUri: Uri): String = KEY_PREFIX + audioUri.toString()

    fun bind(context: Context, audioUri: Uri, lyricUri: Uri) {
        prefs(context).edit().putString(key(audioUri), lyricUri.toString()).apply()
    }

    fun unbind(context: Context, audioUri: Uri) {
        prefs(context).edit().remove(key(audioUri)).apply()
    }

    fun bound(context: Context, audioUri: Uri): Uri? =
        prefs(context).getString(key(audioUri), null)
            ?.takeIf { it.isNotBlank() }
            ?.let { Uri.parse(it) }

    /** 仅用于界面展示，不读取歌词正文。 */
    fun displayName(context: Context, audioUri: Uri): String? {
        val uri = bound(context, audioUri) ?: return null
        return runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment
    }
}
