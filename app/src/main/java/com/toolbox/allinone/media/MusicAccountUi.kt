package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

/**
 * 音乐平台账号中心视觉组件（v41）：
 * - 用各平台品牌色徽标替代泛用音符/对勾图标；登录后优先展示账号真实头像、昵称与会员徽标；
 * - 页面主体与预览稿共用，保证截图与实装一致；样式随四套音乐主题令牌切换。
 */

private data class MusicAccountBrand(
    val glyph: String,
    val start: Color,
    val end: Color,
    val foreground: Color,
)

private fun musicAccountBrand(platform: MusicAccountPlatform): MusicAccountBrand = when (platform) {
    MusicAccountPlatform.NETEASE -> MusicAccountBrand("云", Color(0xFFE3262E), Color(0xFFFF5B62), Color.White)
    MusicAccountPlatform.QQ -> MusicAccountBrand("Q", Color(0xFF12B76A), Color(0xFF4CDB95), Color.White)
    MusicAccountPlatform.KUWO -> MusicAccountBrand("酷", Color(0xFFF27A1A), Color(0xFFFFAE52), Color.White)
    MusicAccountPlatform.KUGOU -> MusicAccountBrand("K", Color(0xFF1677FF), Color(0xFF56B7FF), Color.White)
    MusicAccountPlatform.BILIBILI -> MusicAccountBrand("B", Color(0xFFFB7299), Color(0xFFFF9DB8), Color.White)
    MusicAccountPlatform.QISHUI -> MusicAccountBrand("汽", Color(0xFF161823), Color(0xFF3B4058), Color(0xFF7CF5E3))
}

@Composable
fun MusicAccountBrandAvatar(
    platform: MusicAccountPlatform,
    profile: MusicAccountProfile? = null,
    loggedIn: Boolean = false,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val brand = remember(platform) { musicAccountBrand(platform) }
    val shape = RoundedCornerShape(size * 0.30f)
    val inspection = LocalInspectionMode.current
    val avatarUrl = profile?.avatarUrl.orEmpty()
    val hasRemoteAvatar = avatarUrl.isNotBlank()
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().clip(shape)
                .background(Brush.linearGradient(listOf(brand.start, brand.end))),
            contentAlignment = Alignment.Center,
        ) {
            when {
                hasRemoteAvatar && !inspection -> {
                    // 头像下载失败/离线时保底显示品牌字标，避免只剩一块纯色底。
                    Text(
                        brand.glyph,
                        color = brand.foreground,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.36f).sp,
                    )
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "${platform.title}账号头像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                hasRemoteAvatar && inspection -> {
                    // layoutlib 预览不发起网络请求：用暖色人像底 + 昵称首字模拟真实头像裁切效果。
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(listOf(Color(0xFFF0D8C0), Color(0xFFD9A47F)))
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            profile?.nickname?.trim()?.take(1).orEmpty().ifBlank { brand.glyph },
                            color = Color(0xFF5A2D1B),
                            fontWeight = FontWeight.Bold,
                            fontSize = (size.value * 0.38f).sp,
                        )
                    }
                }
                else -> {
                    Text(
                        brand.glyph,
                        color = brand.foreground,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.36f).sp,
                    )
                }
            }
        }
        if (hasRemoteAvatar) {
            Box(Modifier.fillMaxSize().border(1.5.dp, brand.start.copy(alpha = 0.72f), shape))
        }
        if (loggedIn) {
            val badge = size * 0.32f
            val badgeColor = if (profile?.vip == true) Color(0xFFE0A93B) else Color(0xFF23A36D)
            Box(
                Modifier.align(Alignment.BottomEnd).size(badge).clip(CircleShape).background(badgeColor)
                    .border(1.5.dp, surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (profile?.vip == true) Icons.Default.Star else Icons.Default.Check,
                    contentDescription = if (profile?.vip == true) "会员账号" else "已登录",
                    tint = Color.White,
                    modifier = Modifier.size(badge * 0.62f),
                )
            }
        }
    }
}

@Composable
fun MusicAccountVipChip(label: String, modifier: Modifier = Modifier) {
    val dark = LocalThemeDark.current
    val gold = if (dark) Color(0xFFF1C568) else Color(0xFF9A6712)
    Row(
        modifier.clip(RoundedCornerShape(50)).background(gold.copy(alpha = 0.14f))
            .border(1.dp, gold.copy(alpha = 0.36f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Star, null, tint = gold, modifier = Modifier.size(10.dp))
        Spacer(Modifier.width(2.dp))
        Text(label, color = gold, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun MusicAccountAvatarStack(
    loggedInPlatforms: List<MusicAccountPlatform>,
    profiles: Map<MusicAccountPlatform, MusicAccountProfile>,
) {
    val shown = loggedInPlatforms.distinct().take(3).ifEmpty {
        listOf(MusicAccountPlatform.NETEASE, MusicAccountPlatform.QQ, MusicAccountPlatform.QISHUI)
    }
    val step = 24.dp
    val diameter = 40.dp
    val dark = LocalThemeDark.current
    val ring = if (MusicThemeState.isVoyage()) MusicVoyage.paper(dark) else MaterialTheme.colorScheme.surface
    Box(Modifier.width(diameter + step * (shown.size - 1)).height(diameter)) {
        shown.forEachIndexed { index, platform ->
            Box(
                Modifier.offset(x = step * index).size(diameter).clip(RoundedCornerShape(13.dp))
                    .background(ring).padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                MusicAccountBrandAvatar(
                    platform = platform,
                    profile = profiles[platform],
                    loggedIn = platform in loggedInPlatforms,
                    size = diameter - 4.dp,
                )
            }
        }
    }
}

@Composable
fun MusicAccountSecurityNote(modifier: Modifier = Modifier) {
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = musicUiCard(dark, if (dark) 0.88f else 0.72f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    "账号凭据保护",
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                    color = musicUiInk(dark),
                )
            }
            Text(
                "登录 Cookie 使用 Android Keystore 的 AES-GCM 加密后保存在本机；头像、昵称与会员标识只从对应平台官方接口或你配置的可信桥接读取。退出登录会删除本应用会话与资料缓存，不会把账号密码交给清风工具箱。",
                style = MaterialTheme.typography.bodySmall,
                color = musicUiMuted(dark),
            )
        }
    }
}

private fun accountSubtitle(
    platform: MusicAccountPlatform,
    loggedIn: Boolean,
    profile: MusicAccountProfile?,
): String {
    val nickname = profile?.nickname?.trim().orEmpty()
    return when {
        loggedIn && nickname.isNotBlank() -> "$nickname · ${platform.hint}"
        loggedIn -> "已保存登录态 · ${platform.hint}"
        else -> platform.hint
    }
}

private fun accountPlaybackNote(platform: MusicAccountPlatform, loggedIn: Boolean): String? {
    if (!loggedIn) return null
    return when (platform) {
        MusicAccountPlatform.NETEASE, MusicAccountPlatform.QQ ->
            "账号取链 · 按账号会员权益"
        MusicAccountPlatform.BILIBILI, MusicAccountPlatform.KUGOU, MusicAccountPlatform.QISHUI ->
            "歌单已直连 · 播放按歌名匹配音源"
        MusicAccountPlatform.KUWO -> "歌单经桥接 · 需兼容 API"
        else -> "歌单经桥接 · 会员资料需桥接同步"
    }
}

@Composable
fun MusicAccountPlatformCard(
    platform: MusicAccountPlatform,
    loggedIn: Boolean,
    profile: MusicAccountProfile?,
    onOpenPlaylists: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val shape = RoundedCornerShape(20.dp)
    val playbackNote = accountPlaybackNote(platform, loggedIn)
    Surface(
        shape = shape,
        color = musicUiCard(dark, if (dark) 0.90f else 0.82f),
        border = BorderStroke(
            1.dp,
            if (loggedIn) accent.copy(alpha = 0.30f) else musicUiLine(dark).copy(alpha = 0.70f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MusicAccountBrandAvatar(platform, profile, loggedIn = loggedIn, size = 48.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        platform.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = musicUiInk(dark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (loggedIn && profile?.vip == true) {
                        MusicAccountVipChip(profile.vipLabel.ifBlank { "会员" })
                    }
                }
                Text(
                    accountSubtitle(platform, loggedIn, profile),
                    style = MaterialTheme.typography.bodySmall,
                    color = musicUiMuted(dark),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playbackNote != null) {
                    Text(
                        playbackNote,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = if (platform == MusicAccountPlatform.NETEASE || platform == MusicAccountPlatform.QQ) {
                            accent
                        } else {
                            musicUiMuted(dark).copy(alpha = 0.86f)
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            if (loggedIn) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(
                        onClick = onOpenPlaylists,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) { Text("歌单") }
                    IconButton(onClick = onLogout, modifier = Modifier.size(44.dp)) {
                        Icon(
                            Icons.Default.Logout,
                            contentDescription = "退出登录",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            } else {
                Button(
                    onClick = onLogin,
                    modifier = Modifier.height(44.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) { Text("登录") }
            }
        }
    }
}

/** 账号中心总览主体：真实账号页与截图预览共用同一布局。 */
@Composable
fun MusicAccountOverviewContent(
    loggedInPlatforms: List<MusicAccountPlatform>,
    profiles: Map<MusicAccountPlatform, MusicAccountProfile>,
    statusMessage: String? = null,
    onOpenPlaylists: (MusicAccountPlatform) -> Unit,
    onLogin: (MusicAccountPlatform) -> Unit,
    onLogout: (MusicAccountPlatform) -> Unit,
    onRefreshProfiles: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val loggedSet = remember(loggedInPlatforms) { loggedInPlatforms.toSet() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MusicAccountAvatarStack(loggedInPlatforms, profiles)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "平台账号与歌单",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = musicUiInk(dark),
                    fontFamily = musicUiDisplayFamily(),
                )
                Text(
                    if (loggedInPlatforms.isEmpty()) "登录自己的账号，读取个人歌单与会员权益"
                    else "已连接 ${loggedInPlatforms.size} 个平台 · 个人歌单与会员权益",
                    style = MaterialTheme.typography.bodySmall,
                    color = musicUiMuted(dark),
                )
            }
        }

        MusicAccountSecurityNote()

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "选择音乐平台",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = musicUiInk(dark),
                modifier = Modifier.weight(1f),
            )
            Text(
                "已连接 ${loggedInPlatforms.size}/${MusicAccountPlatform.entries.size}",
                style = MaterialTheme.typography.labelSmall,
                color = musicUiMuted(dark),
            )
            if (onRefreshProfiles != null) {
                IconButton(onClick = onRefreshProfiles, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "刷新账号资料",
                        tint = musicUiMuted(dark),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        MusicAccountPlatform.entries.forEach { platform ->
            MusicAccountPlatformCard(
                platform = platform,
                loggedIn = platform in loggedSet,
                profile = profiles[platform],
                onOpenPlaylists = { onOpenPlaylists(platform) },
                onLogin = { onLogin(platform) },
                onLogout = { onLogout(platform) },
            )
        }

        Text(
            "会员说明：网易云 / QQ 音乐登录后，播放取链会携带你的账号 Cookie，会员曲库与可用音质以账号实际权益及平台返回为准；酷狗 / 汽水 / B 站可直连读取个人歌单，播放时按歌名匹配音源；酷我歌单需配置可信兼容桥接。",
            style = MaterialTheme.typography.labelSmall,
            color = musicUiMuted(dark).copy(alpha = 0.84f),
            lineHeight = 15.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}
