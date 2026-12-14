package com.toolbox.allinone.media

import org.json.JSONObject

/**
 * Shared parser for Netease playlist-shaped JSON. Both the direct client and the compatible
 * proxy expose the same fields under slightly different keys, so keep the fallbacks in one place.
 */
internal fun parseOnlinePlaylist(item: JSONObject): OnlinePlaylist? {
    val id = item.optLong("id")
    val name = item.optString("name").ifBlank { item.optString("title") }
    if (id <= 0L || name.isBlank()) return null

    val creator = item.optJSONObject("creator")
    val tags = item.optJSONArray("tags")?.let { array ->
        (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotBlank() }
        }
    }.orEmpty()

    return OnlinePlaylist(
        id = id,
        name = name,
        coverUrl = normalizeMusicImageUrl(
            item.optString("coverImgUrl")
                .ifBlank { item.optString("coverUrl") }
                .ifBlank { item.optString("picUrl") }
                .ifBlank { item.optString("coverImageUrl") }
        ),
        trackCount = item.optInt("trackCount", item.optInt("songCount", 0)),
        playCount = item.optLong("playCount", item.optLong("play_count", 0L)),
        description = item.optString("description").ifBlank { item.optString("copywriter") },
        creatorName = creator?.optString("nickname").orEmpty().ifBlank { item.optString("creatorName") },
        creatorAvatarUrl = normalizeMusicImageUrl(creator?.optString("avatarUrl")),
        creatorId = creator?.optLong("userId", 0L) ?: 0L,
        tags = tags,
        createTime = item.optLong("createTime", 0L),
        updateTime = item.optLong("updateTime", item.optLong("trackUpdateTime", 0L)),
        subscribedCount = item.optLong("subscribedCount", 0L),
        shareCount = item.optLong("shareCount", 0L),
        commentCount = item.optLong("commentCount", 0L),
        subscribed = item.optBoolean("subscribed", false),
        official = item.optBoolean("official", false) || item.optInt("official", 0) == 1,
        highQuality = item.optBoolean("highQuality", false) || item.optInt("highQuality", 0) == 1,
        category = item.optString("category"),
    )
}

/** Stable Chinese date label used by 每日推荐 cards. */
internal fun musicDailyDateLabel(): String =
    java.text.SimpleDateFormat("M月d日 · EEEE", java.util.Locale.CHINA).format(java.util.Date())
