package com.toolbox.allinone.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * 音乐网络策略：以“少请求、少预取、够用音质”为默认目标。
 * 不做后台偷偷切换网络，只影响取链/预取/自动音质。
 */
object MusicNetworkPolicy {
    const val SMART = "智能"
    const val SAVER = "省流"
    const val WIFI_ONLY = "仅 Wi-Fi"

    enum class Type { WIFI, CELLULAR, OTHER, OFFLINE }

    fun type(context: Context): Type {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return Type.OTHER
        val network = cm.activeNetwork ?: return Type.OFFLINE
        val caps = cm.getNetworkCapabilities(network) ?: return Type.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Type.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Type.CELLULAR
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> Type.OTHER
            else -> Type.OFFLINE
        }
    }

    fun mode(context: Context): String = MusicPlaybackPreferences.networkMode(context)

    /**
     * NET_CAPABILITY_INTERNET only means the network is configured for internet access.
     * Captive portals and networks whose validation has failed can still expose that bit.
     * Require VALIDATED before starting online playback, prefetch or cover/lyrics requests;
     * this avoids repeated timeouts while Android is still checking connectivity.
     */
    fun hasValidatedInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun canUseOnline(context: Context): Boolean {
        if (!hasValidatedInternet(context)) return false
        return when (mode(context)) {
            WIFI_ONLY -> type(context) == Type.WIFI
            else -> type(context) != Type.OFFLINE
        }
    }

    fun effectiveQuality(context: Context, requested: String): String {
        if (requested != MusicPlaybackPreferences.AUTO) return requested
        // 省流模式下自动音质必须降档：旧行为只砍预取不降音质，“省流”名不副实
        if (mode(context) == SAVER) return MusicPlaybackPreferences.ULTRA_SAVER
        return when (type(context)) {
            Type.WIFI -> MusicPlaybackPreferences.HIGH
            // 智能模式在移动网络默认标准音质，减少自动播放/连续切歌的持续流量。
            // 用户仍可手动指定高音质或无损，不会覆盖显式选择。
            Type.CELLULAR -> MusicPlaybackPreferences.STANDARD
            Type.OFFLINE -> MusicPlaybackPreferences.STANDARD
            Type.OTHER -> MusicPlaybackPreferences.STANDARD
        }
    }

    fun maxPrefetchSongs(context: Context): Int = when {
        !canUseOnline(context) -> 0
        mode(context) == SAVER -> 1
        type(context) == Type.CELLULAR -> 1
        type(context) == Type.WIFI -> 3
        else -> 1
    }

    fun maxRaceCandidates(context: Context): Int = when {
        mode(context) == SAVER -> 1
        // 移动网络避免多个候选同时探测造成额外流量；失败后仍会按批次继续尝试。
        type(context) == Type.CELLULAR -> 1
        type(context) == Type.WIFI -> 3
        else -> 1
    }

    fun estimatedMbPerHour(quality: String): Int = when (quality) {
        MusicPlaybackPreferences.ULTRA_SAVER -> 40
        MusicPlaybackPreferences.STANDARD -> 58
        MusicPlaybackPreferences.HIGH -> 86
        MusicPlaybackPreferences.EXTREME -> 144
        MusicPlaybackPreferences.LOSSLESS -> 430
        else -> 86
    }

    fun label(context: Context): String {
        val network = when (type(context)) {
            Type.WIFI -> "Wi-Fi"
            Type.CELLULAR -> "移动网络"
            Type.OTHER -> "其他网络"
            Type.OFFLINE -> "离线"
        }
        return "${mode(context)} · $network"
    }
}
