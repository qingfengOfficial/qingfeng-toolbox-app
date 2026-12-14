package com.toolbox.allinone.media

import android.net.Uri

/**
 * 播放器路由。
 * 使用固定 route（不带 payload），避免不同歌曲 uri 生成不同 route 导致
 * launchSingleTop 失效、返回键需要按多次的问题。
 * 待播放 uri 通过静态变量 [pendingUri] 传递，播放器 composable 读取后立即消费。
 */
object MediaPlayerRoute {
    const val pattern = "media_player"

    @Volatile
    private var pendingUri: Uri? = null

    fun create(uri: Uri): String {
        pendingUri = uri
        return pattern
    }

    /** 读取并消费待播放 uri（只允许读取一次） */
    fun consumeUri(): Uri? = pendingUri.also { pendingUri = null }
}
