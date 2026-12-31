package com.toolbox.allinone.media

/**
 * Video API presets extracted from the user-provided 参考版 APK.
 *
 * These are third-party AppleCMS endpoints, not Qingfeng-hosted services. They can be used in
 * two ways: the bulk-import sheet fills the list and the user confirms the import; or the cinema
 * "接口" channel reads them directly with the same HTTPS/public-URL policy. No request headers
 * are bundled and the app never hosts or re-uploads the third-party video content.
 */
data class VoyageVideoApiPreset(
    val key: String,
    val name: String,
    val endpoint: String,
)

object VoyageVideoApiPresets {
    private val entries = listOf(
        VoyageVideoApiPreset("ruyi", "如意资源", "https://cj.rytvapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("guangsu", "光速资源", "https://api.guangsuapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("wujin", "无尽资源", "https://api.wujinapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("huya", "虎牙资源", "https://www.huyaapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("hhzy", "豪华资源", "https://hhzyapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("subo", "速播资源", "https://subocj.com/api.php/provide/vod"),
        VoyageVideoApiPreset("bdzy", "百度云资源", "https://api.apibdzy.com/api.php/provide/vod"),
        VoyageVideoApiPreset("md", "魔都动漫", "https://www.mdzyapi.com/api.php/provide/vod"),
        VoyageVideoApiPreset("hongniu", "红牛资源", "https://www.hongniuzy2.com/api.php/provide/vod"),
        VoyageVideoApiPreset("jinying", "金鹰资源", "https://jyzyapi.com/provide/vod/from/jinyingm3u8/at/json"),
        VoyageVideoApiPreset("zy360", "360 资源", "https://360zyzz.com/api.php/provide/vod"),
    )

    fun presets(): List<VoyageVideoApiPreset> = entries

    fun asImportText(): String = entries.joinToString("\n") { "${it.name},${it.endpoint},CMS" }

    fun count(): Int = entries.size

    /**
     * Build read-only [VideoApiSource] records for the cinema channel. The source id is stable
     * (stable preset key prefix) so merged search results and favorites stay consistent across launches.
     */
    internal fun sources(): List<VideoApiSource> = entries.map { preset ->
        VideoApiSource(
            id = "voyage:${preset.key}",
            name = "内置·${preset.name}",
            kind = "CMS",
            endpoint = preset.endpoint,
        )
    }
}