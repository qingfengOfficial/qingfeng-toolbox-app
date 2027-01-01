#!/usr/bin/env python3
"""功能内自有主题一致性审计。

音乐、阅读、清风影厅/视频等模块有独立配色与形状体系，不能从侧路由进入时退回全局主题，
也不能把全局主题令牌硬套进模块自有主题；同时功能作用域必须覆盖配色、形状、字阶与 Mochi 主题桥。
"""
from __future__ import annotations
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
errors: list[str] = []


def read(rel: str) -> str:
    path = ROOT / rel
    if not path.exists():
        errors.append(f"缺少文件：{rel}")
        return ""
    return path.read_text(encoding="utf-8", errors="ignore")


def need(rel: str, needle: str, label: str) -> None:
    if needle not in read(rel):
        errors.append(f"{label}：{rel} 未找到 {needle!r}")


# 视频模块：视频中心配色 + VideoThemeScope，独立路由（短剧/影厅/云端源弹窗）也必须包裹
need("media/VideoCenterScreen.kt", "internal fun videoColorScheme(isDark: Boolean)", "视频自有配色开放给模块内复用")
need("media/VideoTheme.kt", "internal fun VideoThemeScope(", "视频主题作用域")
need("media/VideoTheme.kt", "colorScheme = videoColorScheme(dark)", "视频主题作用域注入自有配色")
need("media/VideoCloudSourcesUi.kt", "VideoThemeScope {\n    AlertDialog(", "云端影视源提醒弹窗使用视频主题")
need("media/VideoShortDramaScreen.kt", "if (showReleasedDialog) {\n        VideoThemeScope {", "短剧上线提醒弹窗使用视频主题")
need("media/VideoShortDramaScreen.kt", "VideoThemeScope {\n        ModalBottomSheet(", "短剧选集面板使用视频主题")
need("media/VideoShortDramaScreen.kt", "VideoThemeScope {\n        VideoShortDramaScreenContent(", "短剧整页进入视频主题作用域")
if "MaterialTheme(colorScheme = videoColorScheme(" in read("media/VideoCenterScreen.kt"):
    errors.append("视频中心不应绕过 VideoThemeScope 直接包 MaterialTheme")

# 阅读模块：阅读空间、换源更新页共用暖纸书卷主题与顶部栏
need("reader/ReaderHubScreen.kt", "internal fun readerColorScheme(isDark: Boolean)", "阅读暖纸主题开放给模块内复用")
need("reader/ReaderHubScreen.kt", "internal fun readerBackgroundColors(isDark: Boolean)", "阅读暖纸背景共用")
need("reader/ReaderHubScreen.kt", "internal fun ReaderHubTopBar(", "阅读顶部栏开放给模块内复用")
need("reader/ReaderHubScreen.kt", "internal fun ReaderHubTheme(", "阅读空间完整主题作用域")
need("reader/ReaderSourceCenterScreen.kt", "ReaderHubTheme {", "换源更新页使用阅读暖纸主题作用域")
need("reader/ReaderSourceCenterScreen.kt", "Brush.verticalGradient(readerBackgroundColors(isDark))", "换源更新页使用阅读暖纸背景")
need("reader/ReaderSourceCenterScreen.kt", "ReaderHubTopBar(", "换源更新页使用阅读顶部栏")
need("reader/ReaderSourceCenterScreen.kt", "shape = RoundedCornerShape(18.dp)", "换源更新页卡片使用阅读圆角")
if "QfTopAppBar" in read("reader/ReaderSourceCenterScreen.kt"):
    errors.append("阅读换源更新页不应回退到全局 QfTopAppBar")
if "QfSurface(" in read("reader/ReaderSourceCenterScreen.kt"):
    errors.append("阅读换源更新页不应回退到全局 QfSurface")
need("reader/ReaderPalette.kt", "LocalThemeStyle provides style", "阅读器主题作用域提供暖纸风格令牌")
need("reader/ReaderPalette.kt", "qfThemeTypography(style, fontChoice)", "阅读器主题作用域使用暖纸字阶")

# 音乐模块：保留独立音乐主题表面/弹层包装，所有独立路由进入完整音乐主题 + 音乐背景
need("media/MusicGlass.kt", "fun MusicThemeBottomSheet(", "音乐主题底部弹层")
need("media/MusicGlass.kt", "fun MusicThemeAlertDialog(", "音乐主题弹窗")
need("media/MusicGlass.kt", "fun musicDialogShape()", "音乐主题弹窗圆角")
need("media/MusicGlass.kt", "fun MusicThemeScope(", "音乐完整主题作用域")
need("media/MusicGlass.kt", "fun MusicRouteTheme(", "音乐独立路由主题外壳")
need("media/MusicHomeScreen.kt", "MusicThemeScope {", "音乐首页使用完整音乐主题")
need("media/MusicSearchScreen.kt", "background(Color.Transparent)", "音乐搜索页不覆盖音乐环境背景")
need("media/MusicProfileScreen.kt", "containerColor = Color.Transparent", "音乐我的页不覆盖音乐环境背景")
main = read("ui/MainScreen.kt")
if main.count("MusicRouteTheme {") < 15:
    errors.append("音乐独立路由未全部包入 MusicRouteTheme")
if "MaterialTheme(colorScheme = musicColorScheme(" in main:
    errors.append("MainScreen 仍直接包 musicColorScheme，独立路由会绕过完整音乐主题")

# 清风影厅：自有影院配色作用域，播放器独立路由也必须进入
need("media/onlinecinema/CinemaHallUi.kt", "fun cinemaColorScheme(isDark: Boolean)", "影厅自有配色")
need("media/onlinecinema/CinemaTheme.kt", "fun CinemaThemeScope(", "影厅完整主题作用域")
need("media/onlinecinema/OnlineCinemaScreen.kt", "CinemaThemeScope(LocalThemeDark.current) {", "影厅页使用自有主题")
need("media/onlinecinema/OnlineCinemaPlayerScreen.kt", "CinemaThemeScope(dark = true) {", "影厅播放器使用深色影院主题")

if errors:
    print("功能内自有主题一致性审计：失败")
    for e in errors:
        print("  -", e)
    sys.exit(1)
print("功能内自有主题一致性审计：通过（视频 / 阅读 / 音乐 / 影厅）")
