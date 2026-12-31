package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.media.MusicAccountOverviewContent
import com.toolbox.allinone.media.MusicAccountPlatform
import com.toolbox.allinone.media.MusicAccountProfile
import com.toolbox.allinone.media.MusicAmbientBackdrop
import com.toolbox.allinone.media.MusicThemeState
import com.toolbox.allinone.media.MusicVoyage
import com.toolbox.allinone.media.musicColorScheme
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

/**
 * v41 音乐平台账号中心预览：使用账号页真实组件与样例资料，
 * 验证平台品牌头像、真实头像裁切、昵称与会员徽标、以及四套主题令牌适配。
 */

@Composable
private fun accountShowcase(style: String, content: @Composable () -> Unit) {
    MusicThemeState.set(style)
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = musicColorScheme(false)) {
            CompositionLocalProvider(LocalMotionEnabled provides false) {
                content()
            }
        }
    }
}

private val voyageAccountProfiles = mapOf(
    MusicAccountPlatform.NETEASE to MusicAccountProfile(
        platform = MusicAccountPlatform.NETEASE,
        userId = "10086",
        nickname = "清风",
        avatarUrl = "https://example.invalid/avatar-netease.png",
        vip = true,
        vipLabel = "黑胶VIP",
        fetchedAt = 1L,
    ),
    MusicAccountPlatform.QQ to MusicAccountProfile(
        platform = MusicAccountPlatform.QQ,
        userId = "10010",
        nickname = "晚风",
        avatarUrl = "",
        vip = true,
        vipLabel = "绿钻SVIP",
        fetchedAt = 1L,
    ),
)

@PreviewTest
@Preview(name = "音乐账号中心Voyage", widthDp = 390, heightDp = 950, showBackground = true)
@Composable
fun MusicAccountVoyageShowcaseScreenshot() = accountShowcase("voyage") {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            MusicAccountOverviewContent(
                loggedInPlatforms = listOf(MusicAccountPlatform.NETEASE, MusicAccountPlatform.QQ),
                profiles = voyageAccountProfiles,
                statusMessage = "网易云音乐登录态已加密保存 · 黑胶VIP 已识别。",
                onOpenPlaylists = {},
                onLogin = {},
                onLogout = {},
                onRefreshProfiles = {},
            )
        }
    }
}

private val nativeAccountProfiles = mapOf(
    MusicAccountPlatform.BILIBILI to MusicAccountProfile(
        platform = MusicAccountPlatform.BILIBILI,
        userId = "20001",
        nickname = "海盐气泡",
        avatarUrl = "https://example.invalid/avatar-bili.png",
        vip = true,
        vipLabel = "大会员",
        fetchedAt = 2L,
    ),
    MusicAccountPlatform.KUWO to MusicAccountProfile(
        platform = MusicAccountPlatform.KUWO,
        userId = "30001",
        nickname = "慢车听众",
        avatarUrl = "",
        vip = false,
        vipLabel = "",
        fetchedAt = 2L,
    ),
)

@PreviewTest
@Preview(name = "音乐账号中心原生", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun MusicAccountNativeShowcaseScreenshot() = accountShowcase("native") {
    MusicAmbientBackdrop(accent = MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.tertiary) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            MusicAccountOverviewContent(
                loggedInPlatforms = listOf(MusicAccountPlatform.BILIBILI, MusicAccountPlatform.KUWO),
                profiles = nativeAccountProfiles,
                statusMessage = null,
                onOpenPlaylists = {},
                onLogin = {},
                onLogout = {},
                onRefreshProfiles = {},
            )
        }
    }
}
