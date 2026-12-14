package com.toolbox.allinone.media

/**
 * Video API presets extracted from the user-provided Voyage 1.0.17 APK.
 *
 * These are third-party AppleCMS endpoints, not Qingfeng-hosted services. They are kept
 * opt-in: the bulk-import sheet fills the list and the user still has to review and confirm
 * the import. Only HTTPS endpoints are included so the normal public-URL policy applies.
 */
internal object VoyageVideoApiPresets {
    private data class Preset(val name: String, val endpoint: String)

    private val entries = listOf(
        Preset("如意", "https://cj.rytvapi.com/api.php/provide/vod"),
        Preset("如意备用", "https://bycj.rytvapi.com/api.php/provide/vod"),
        Preset("如意影视", "https://cj.rycjapi.com/api.php/provide/vod"),
        Preset("暴风资源", "https://bfzyapi.com/api.php/provide/vod"),
        Preset("PG 影视", "https://pg.cttv.vip/api.php/provide/vod"),
        Preset("影视星球", "https://www.ysxq.cc/api.php/provide/vod"),
        Preset("极速资源", "https://jszyapi.com/api.php/provide/vod"),
        Preset("无尽资源", "https://api.wujinapi.com/api.php/provide/vod"),
        Preset("西瓜资源", "https://caiji.xgzyapi.com/api.php/provide/vod"),
        Preset("量子采集", "https://cj.lzcaiji.com/api.php/provide/vod"),
        Preset("量子资源", "https://cj.lziapi.com/api.php/provide/vod"),
        Preset("电影天堂", "https://caiji.dyttzyapi.com/api.php/provide/vod"),
        Preset("非凡资源", "https://api.ffzyapi.com/api.php/provide/vod"),
        Preset("光速资源", "https://api.guangsuapi.com/api.php/provide/vod"),
        Preset("猫眼资源", "https://api.maoyanapi.top/api.php/provide/vod"),
        Preset("360 资源", "https://360zy.com/api.php/provide/vod"),
    )

    fun asImportText(): String = entries.joinToString("\n") { "${it.name},${it.endpoint},CMS" }

    fun count(): Int = entries.size
}
