#!/usr/bin/env python3
"""Round v41 静态回归：音乐平台账号头像/品牌图标更新、账号资料与会员标识、网易云/QQ 登录账号取链。"""
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def check(name, cond):
    checks.append((name, bool(cond)))


def read(rel):
    return (APP / rel).read_text(encoding="utf-8")


repo = read("media/MusicAccountRepository.kt")
ncm = read("media/NcmDirectClient.kt")
qq = read("media/LxMusicResolver.kt")
resolver = read("media/MusicPlaybackResolver.kt")
api = read("media/MusicApiClient.kt")
sheet = read("media/MusicAccountCenterSheet.kt")
ui = read("media/MusicAccountUi.kt")
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/MusicAccountUiScreenshotTest.kt"
preview = preview_path.read_text(encoding="utf-8")
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")

# ---- 账号资料模型与缓存 ----
check("存在账号公开资料模型 MusicAccountProfile", "data class MusicAccountProfile(" in repo and all(k in repo for k in ["avatarUrl", "nickname", "vipLabel", "fetchedAt"]))
check("资料缓存使用独立 prefs 且登出/换号清理", 'PROFILE_PREFS = "qf_music_platform_profiles"' in repo and repo.count("remove(\"profile_") >= 2)
check("支持本机缓存读取、24 小时刷新与强制刷新", all(k in repo for k in ["fun cachedProfile(", "suspend fun refreshProfile(", "suspend fun forceRefreshProfile(", "PROFILE_TTL_MS"]))
check("网易云资料读取官方账号接口并解析黑胶VIP", "https://music.163.com/api/nuser/account/get" in repo and "account?.optInt(\"vipType\"" in repo and '"黑胶VIP"' in repo)
check("B站资料读取 nav 接口并解析大会员", "https://api.bilibili.com/x/web-interface/nav" in repo and "vipStatus" in repo and '"大会员"' in repo)
check("桥接平台资料仅读取可信桥接 /api/v1/user/profile", "/api/v1/user/profile?source=" in repo and "isTrustedBridgeUrl(base)" in repo)
check("头像 URL 规范为 HTTPS 且资料接口失败不阻塞", "normalizeAvatarUrl" in repo and "startsWith(\"http://\"" in repo and ".getOrNull()" in repo[repo.index("suspend fun refreshProfile("):repo.index("suspend fun forceRefreshProfile(")])

# ---- 网易云账号取链 ----
check("NcmDirectClient 保留游客 Cookie 并合并账号 Cookie", "private fun cookieHeader(accountCookie: String?)" in ncm and "return \"$COOKIE; $account\"" in ncm)
check("songUrlGet 支持 accountCookie 并透传 GET", "suspend fun songUrlGet(songId: Long, br: Int = 320000, accountCookie: String? = null)" in ncm and "accountCookie = accountCookie" in ncm)
check("无损请求使用 flac 编码，其余 mp3", '"encodeType" to if (tryBr >= 900_000) "flac" else "mp3"' in ncm)
check("linuxapi songUrl 支持账号 Cookie", "suspend fun songUrl(songId: Long, br: Int = 320000, accountCookie: String? = null)" in ncm and "accountCookie = accountCookie" in ncm)
check("账号优先取链：先账号 v1/linuxapi，再游客 v1/linuxapi", "suspend fun songUrlAccountOrGuest(" in ncm and ncm.index("songUrlGet(songId, br, accountCookie)") < ncm.index("songUrlGet(songId, br)"))
check("网易云账号 Cookie 只发 music.163.com 原生客户端", "conn.setRequestProperty(\"Cookie\", cookieHeader(accountCookie))" in ncm)

# ---- QQ 账号取链 ----
check("QQ qqPlayUrl 支持 accountCookie 参数", "suspend fun qqPlayUrl(songmid: String, quality: String = \"128k\", accountCookie: String? = null)" in qq)
check("QQ 从 Cookie 提取真实 uin 并声明 loginflag", "cookieUin" in qq and 'put("uin", cookieUin ?: "0")' in qq and 'put("loginflag", 1)' in qq)
check("QQ 登录请求带 Cookie 头和音质 filename", 'conn.setRequestProperty("Cookie", cookie)' in qq and 'put("filename", JSONArray().put(' in qq)
check("QQ 音质 filename 映射 128k/320k/flac", all(t in qq for t in ['"F000"', '"M800"', '"M500"']))
check("QQ 账号链路失败自动回退游客请求", "request(cookie, withFilename = true)?.let { return@withContext it }" in qq and "request(null, withFilename = false)" in qq)

# ---- 回退链接入 ----
check("播放解析器读取网易云/QQ 账号 Cookie", "MusicAccountPlatform.NETEASE" in resolver and "MusicAccountPlatform.QQ" in resolver and "neteaseAccountCookie" in resolver and "qqAccountCookie" in resolver)
prio = resolver[resolver.index("⓪ 已登录账号原生取链优先"):resolver.index("// ① 【多源】")]
check("账号取链层位于匿名 JS 多源之前", resolver.index("⓪ 已登录账号原生取链优先") < resolver.index("// ① 【多源】") and "songUrlAccountOrGuest" in prio and "qqPlayUrl(item.songmid, quality, qqAccountCookie)" in prio)
check("账号取链结果标记登录账号来源", '"网易云 · 登录账号"' in resolver and '"QQ · 登录账号"' in resolver)
check("已尝试账号链路后原生层不重复请求", "accountNeteaseTried = true" in resolver and "accountQqTried = true" in resolver and "!accountNeteaseTried" in resolver and "!accountQqTried" in resolver)
check("跨源回退同样携带账号 Cookie", "qqPlayUrl(bestQq.songmid, quality, qqAccountCookie)" in resolver and "songUrlAccountOrGuest(bestNcm.id, br, neteaseAccountCookie)" in resolver)
fb = api[api.index("private suspend fun neteaseFallback("):api.index("private suspend fun resolveUrlAnyInner(")]
check("网易云兜底取链使用账号 Cookie 并区分来源标签", "NcmDirectClient.songUrlGet(songId, br, accountCookie)" in fb and "NcmDirectClient.songUrl(songId, br, accountCookie)" in fb and "accountLabel" in fb)
check("代理模式也优先本机账号取链，Cookie 不经过代理", "自定义代理模式下也优先尝试本机原生账号取链" in fb and "songUrlAccountOrGuest(songId, br, accountCookie)" in fb)

# ---- 账号歌单曲目按原生 ID 播放 ----
check("新增 rememberAccountTrack 按平台原生 ID 注册取链项", "fun rememberAccountTrack(context: Context, track: MusicAccountTrack): OnlineSong?" in api and '"netease" -> "wy"' in api and '"qq" -> "tx"' in api)
for label, tok in [("单曲播放", "val nativeSong = MusicApiClient.rememberAccountTrack(context, track)"),
                   ("整单播放", "val nativeQueue = sourceTracks.mapNotNull { MusicApiClient.rememberAccountTrack(context, it) }"),
                   ("歌曲下载", "MusicApiClient.rememberAccountTrack(context, track)?.let { return it }")]:
    check(f"账号中心{label}优先平台原生曲目", tok in sheet)

# ---- 账号中心 UI ----
check("六平台均有专属品牌头像字标与品牌色", all(t in ui for t in ['MusicAccountPlatform.NETEASE -> MusicAccountBrand("云"', 'MusicAccountPlatform.QQ -> MusicAccountBrand("Q"', 'MusicAccountPlatform.KUWO -> MusicAccountBrand("酷"', 'MusicAccountPlatform.KUGOU -> MusicAccountBrand("K"', 'MusicAccountPlatform.BILIBILI -> MusicAccountBrand("B"', 'MusicAccountPlatform.QISHUI -> MusicAccountBrand("汽"']))
check("头像组件登录后优先加载真实头像，预览模式跳过网络", "AsyncImage(" in ui and "LocalInspectionMode.current" in ui and "hasRemoteAvatar && !inspection" in ui)
check("头像带登录/会员状态角标与品牌描边", "badgeColor = if (profile?.vip == true)" in ui and "Icons.Default.Star" in ui and "Icons.Default.Check" in ui and "hasRemoteAvatar" in ui)
check("新增会员徽标 MusicAccountVipChip", "fun MusicAccountVipChip(" in ui and "黑胶VIP" in repo and "MusicAccountVipChip(profile.vipLabel" in ui)
check("头部头像堆叠展示已登录平台并替代泛用音符图标", "MusicAccountAvatarStack(" in ui and "val step = 24.dp" in ui)
check("账号页主体使用共享组件并随四套主题令牌切换", "fun MusicAccountOverviewContent(" in ui and "MusicAccountPlatformCard(" in ui and all(t in ui for t in ["musicUiInk(dark)", "musicUiMuted(dark)", "musicUiAccent(dark)", "musicUiCard(", "musicUiLine(dark)"]))
check("账号卡片展示昵称、会员权益提示与真实操作", all(t in ui for t in ["accountSubtitle(", "账号取链 · 按账号会员权益", "收藏夹与账号资料已同步", "Text(\"歌单\")", "contentDescription = \"退出登录\""]))
check("会员说明不夸大：以账号实际权益及平台返回为准", "会员曲库与可用音质以账号实际权益及平台返回为准" in ui and "其它平台需配置可信兼容桥接后才能同步会员资料" in ui)
check("账号中心接入共享总览并展示刷新资料", "MusicAccountOverviewContent(" in sheet and "profileRefreshTick++" in sheet and "forceRefreshProfile(context, platform)" in sheet)
check("登录/登出清理 URL 缓存使新账号立即生效", sheet.count("MusicUrlCache.clear(context)") >= 2)
check("登录成功识别会员后更新提示与头像资料", 'append(" · ${profile.vipLabel} 已识别")' in sheet and "profiles = profiles + (platform to profile)" in sheet)
check("返回歌单页头部展示平台头像/VIP 徽标", "MusicAccountBrandAvatar(platform, activeProfile, loggedIn = true, size = 36.dp)" in sheet and "if (activeProfile?.vip == true) MusicAccountVipChip(" in sheet)
check("旧版通用对勾/音符平台行图标已移除", "Icons.Default.CheckCircle" not in sheet and "Icons.Default.LibraryMusic" not in sheet)

# ---- 预览与图册 ----
check("新增账号中心截图预览（Voyage + 原生）", preview_path.exists() and "音乐账号中心Voyage" in preview and "音乐账号中心原生" in preview and preview.count("MusicAccountOverviewContent(") == 2)
ALBUM = ROOT.parent / "界面设计图-v2.6"
idx = (ALBUM / "索引.txt").read_text(encoding="utf-8")
for n in ["83-音乐账号中心.png", "84-音乐账号中心-原生主题.png"]:
    fp = ALBUM / n
    ok = fp.exists() and fp.stat().st_size > 200_000
    if ok:
        b = fp.read_bytes()
        ok = f"{n}\t{len(b)} bytes\t{hashlib.sha256(b).hexdigest()[:12]}" in idx
    check(f"图册账号中心预览及索引 {n}", ok)

# ---- 应用内版本公告 ----
ver = (APP / "core/AppVersion.kt").read_text(encoding="utf-8")
ann = ver[ver.index("val ANNOUNCEMENTS = listOf("):]
check("公告列表新增 2026-12-19 v2.6 公告并排在最前", 'id = "v2_6_weather_music_accounts_2026_12_19"' in ann and ann.index('v2_6_weather_music_accounts_2026_12_19') < ann.index('v2_6_enhancements_2026_12_17'))
check("新公告覆盖天气视觉、音乐 Voyage、账号会员与桥接说明", all(t in ver for t in ["ANNOUNCEMENT_BODY_2026_12_19_V26", "动态卫星云图", "四套主题统一信息排版", "品牌色头像", "Android Keystore 的 AES-GCM", "会员同步需配置可信兼容桥接"]))

# ---- 版本冻结 ----
check("版本保持 2.6 / 26 未升版", 'versionName = "2.6"' in gradle and "versionCode = 26" in gradle)

failed = [n for n, ok in checks if not ok]
for i, (n, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {n}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
