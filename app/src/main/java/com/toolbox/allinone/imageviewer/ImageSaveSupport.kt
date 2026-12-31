package com.toolbox.allinone.imageviewer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed class ImageSaveResult {
    data class Success(val uri: Uri, val displayName: String) : ImageSaveResult()
    data class Failure(val message: String) : ImageSaveResult()
}

/**
 * 把 SAF 里的图片写进统一目录：Download/清风工具箱/photos，Android 10+ 免存储权限。
 * 重名不覆盖，依次尝试 原名、-1、-2、-3。
 */
object ImageSaveSupport {

    private const val ALBUM_DIR = "Download/清风工具箱/photos"
    private const val MAX_ATTEMPTS = 4

    suspend fun saveToGallery(
        context: Context,
        source: Uri,
        baseName: String,
        extension: String,
        mimeType: String,
    ): ImageSaveResult = withContext(Dispatchers.IO) {
        var lastError = "无法创建相册条目"
        for (attempt in 0 until MAX_ATTEMPTS) {
            val displayName = ImageMeta.galleryFileName(baseName, extension, attempt)
            when (val result = writeOnce(context, source, displayName, mimeType)) {
                is ImageSaveResult.Success -> return@withContext result
                is ImageSaveResult.Failure -> lastError = result.message
            }
        }
        ImageSaveResult.Failure(lastError)
    }

    private fun writeOnce(
        context: Context,
        source: Uri,
        displayName: String,
        mimeType: String,
    ): ImageSaveResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, ALBUM_DIR)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val target = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return ImageSaveResult.Failure("图片目录不可写")

        val copied = runCatching {
            resolver.openOutputStream(target, "w")?.use { output ->
                resolver.openInputStream(source)?.use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                } ?: throw IOException("源文件不可读")
            } ?: throw IOException("无法写入相册")
        }

        if (copied.isFailure) {
            runCatching { resolver.delete(target, null, null) }
            return ImageSaveResult.Failure(copied.exceptionOrNull()?.message ?: "写入相册失败")
        }

        val publish = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        runCatching { resolver.update(target, publish, null, null) }
        return ImageSaveResult.Success(target, displayName)
    }

    fun albumPathLabel(): String = "保存位置 · " + ALBUM_DIR
}
