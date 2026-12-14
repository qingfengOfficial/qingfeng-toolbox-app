package com.toolbox.allinone.imageviewer

import android.net.Uri

data class GalleryImage(
    val uri: Uri,
    val name: String,
)

/**
 * 同目录图片清单，只放在内存里，进程重建即清空。
 * 由文件浏览在打开图片前写入，看图页读取后定位当前图；其它入口（图片选择器）读不到就退回单图。
 */
object ImageGalleryStore {
    private const val MAX_ITEMS = 200

    @Volatile
    private var images: List<GalleryImage> = emptyList()

    fun set(items: List<GalleryImage>) {
        images = items.take(MAX_ITEMS)
    }

    fun snapshot(): List<GalleryImage> = images

    fun indexOf(uri: Uri): Int = images.indexOfFirst { it.uri == uri }

    fun clear() {
        images = emptyList()
    }
}
