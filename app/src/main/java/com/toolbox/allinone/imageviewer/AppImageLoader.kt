package com.toolbox.allinone.imageviewer

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 全局 ImageLoader：在默认组件上补 SVG 解码与 ImageDecoder（动图 GIF/WebP、HEIC/AVIF 走系统解码）。
 * 只在真正需要解码时构建，避免拖慢启动。
 */
object AppImageLoader {
    @Volatile
    private var loader: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        loader ?: synchronized(this) {
            loader ?: ImageLoader.Builder(context.applicationContext)
                .components {
                    add(SvgDecoder.Factory())
                    add(ImageDecoderDecoder.Factory())
                }
                .crossfade(true)
                .build()
                .also { loader = it }
        }
}

data class ImageFacts(
    val width: Int,
    val height: Int,
    val bytes: Long,
    val mime: String,
)

/** 只读文件头拿像素尺寸与大小，不分配整张位图。 */
object ImageProbe {
    suspend fun read(context: Context, uri: Uri): ImageFacts? = withContext(Dispatchers.IO) {
        runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
            val width = options.outWidth
            val height = options.outHeight
            if (width <= 0 || height <= 0) return@runCatching null
            ImageFacts(
                width = width,
                height = height,
                bytes = querySize(context, uri),
                mime = context.contentResolver.getType(uri) ?: (options.outMimeType ?: "image/*"),
            )
        }.getOrNull()
    }

    private fun querySize(context: Context, uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}
