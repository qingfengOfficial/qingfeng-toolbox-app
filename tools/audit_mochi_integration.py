#!/usr/bin/env python3
"""R127/R128/R129/R130/R131/R132/R133/R134/R140 官方组件库与源码组件静态审计。

不跑 Gradle。检查：
1. app/build.gradle.kts 含核心库与 6 个已发布子模块 0.7.0；mochi-markdown 未发布 Maven，
   不得写成 Maven 依赖，必须以源码形式放在 ui/feice/mochi/markdown/，并配 org.jetbrains:markdown:0.7.18。
2. 源码目录含 Markdown 10 个 .kt 文件与 main 分支新增组件 10 个 .kt 文件，均保留 Apache-2.0 SPDX 头。
3. 最小兼容层 QfMochiMainCompat.kt 存在（internal 辅助函数改名实现）。
4. 图册页存在并调用真实库组件（列表/按钮/开关/滑块/芯片/分段/输入/弹窗/提示/隐私/进度/外观/图标/桥接/读数/Markdown/新增组件）。
5. 路由、MainScreen 注册、SettingsScreen 入口齐全。
6. 界面文案不含参考品牌名（Mochi / Voyage / 彩云）。
7. 许可文件与第三方声明存在；versionCode 26 / versionName 2.6 未改。
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MARKDOWN = JAVA.parents[2] / "ui/feice/mochi/markdown"
MOCHI_SRC = JAVA.parents[2] / "ui/feice/mochi"
COMPAT = JAVA / "ui/theme/QfMochiMainCompat.kt"
GRADLE = ROOT / "app/build.gradle.kts"
GALLERY = JAVA / "ui/screens/MochiGalleryScreen.kt"
ROUTES = JAVA / "ui/QfRoutes.kt"
MAIN = JAVA / "ui/MainScreen.kt"
SETTINGS = JAVA / "ui/screens/SettingsScreen.kt"
SCREENS = JAVA / "ui/screens"
NOTICES = ROOT / "THIRD_PARTY_NOTICES.md"
LICENSE = ROOT / "licenses/mochi-compose-Apache-2.0.txt"
LUCIDE = ROOT / "licenses/mochi-icons-Lucide-ISC.txt"
JB_MARKDOWN_LICENSE = ROOT / "licenses/jetbrains-markdown-Apache-2.0.txt"

MARKDOWN_FILES = (
    "MochiMarkdown.kt",
    "MochiMarkdownDefaults.kt",
    "MochiMarkdownDocument.kt",
    "MarkdownBlockReader.kt",
    "MarkdownEscapes.kt",
    "MarkdownGeometry.kt",
    "MarkdownInlineReader.kt",
    "MarkdownRowLayout.kt",
    "MarkdownTable.kt",
    "MarkdownText.kt",
)

MAIN_COMPONENT_FILES = (
    "basic/MochiLoadingButton.kt",
    "basic/MochiStat.kt",
    "basic/MochiMessageBubble.kt",
    "basic/MochiMessageBubbleDefaults.kt",
    "effect/content/ExpandableTextLayout.kt",
    "effect/content/MochiExpandableText.kt",
    "list/MochiListInputRow.kt",
    "list/MochiLoadMore.kt",
    "picker/DateRangeText.kt",
    "picker/MochiDateRangeField.kt",
)

failures: list[str] = []


def need(path: Path, token: str, label: str) -> None:
    if not path.exists():
        failures.append(f"{path.relative_to(ROOT)} 不存在（{label}）")
        return
    if token not in path.read_text(encoding="utf-8"):
        failures.append(f"{path.relative_to(ROOT)} 缺少 {token}（{label}）")


def main() -> None:
    for module in ("mochi-compose", "mochi-ios", "mochi-nothing", "mochi-icons", "mochi-material3", "mochi-nav-typed", "mochi-navigation3"):
        need(GRADLE, f'implementation("io.github.feice11:{module}:0.7.0")', f"缺少 {module} 依赖")
    gradle_text = GRADLE.read_text(encoding="utf-8") if GRADLE.exists() else ""
    if re.search(r'implementation\("io\.github\.feice11:mochi-markdown:', gradle_text):
        failures.append("mochi-markdown 未发布 Maven，不应写入依赖")
    if 'implementation("org.jetbrains:markdown:0.7.18")' not in gradle_text:
        failures.append("缺少 Markdown 解析器依赖 org.jetbrains:markdown:0.7.18")
    if "versionCode = 26" not in gradle_text or 'versionName = "2.6"' not in gradle_text:
        failures.append("versionCode 26 / versionName 2.6 被改动")

    if not MARKDOWN.exists():
        failures.append("ui/feice/mochi/markdown 源码目录不存在")
    else:
        for name in MARKDOWN_FILES:
            path = MARKDOWN / name
            if not path.exists():
                failures.append(f"缺少 Markdown 上游源文件 {name}")
                continue
            text = path.read_text(encoding="utf-8")
            if len(text) < 100:
                failures.append(f"{name} 内容异常短")
            if "SPDX-License-Identifier: Apache-2.0" not in text[:300]:
                failures.append(f"{name} 缺少 Apache-2.0 SPDX 文件头")
            if "package ui.feice.mochi.markdown" not in text:
                failures.append(f"{name} 包名不是 ui.feice.mochi.markdown")

    # R129：main 分支新增组件源码（10 个公共组件相关文件；MochiLabeledIconButton / SecondaryClick 因强耦合内部实现未纳入）
    for rel in MAIN_COMPONENT_FILES:
        path = MOCHI_SRC / rel
        if not path.exists():
            failures.append(f"缺少 main 新增组件源文件 {rel}")
            continue
        text = path.read_text(encoding="utf-8")
        if "SPDX-License-Identifier: Apache-2.0" not in text[:300]:
            failures.append(f"{rel} 缺少 Apache-2.0 SPDX 文件头")
        if "package ui.feice.mochi." not in text:
            failures.append(f"{rel} 包名被改动")
    # R130：补齐带标签图标按钮（基于 0.7.0 公开 MochiIconButton 等价实现）；SecondaryClick 仍不纳入
    labeled = MOCHI_SRC / "basic/MochiLabeledIconButton.kt"
    if not labeled.exists():
        failures.append("缺少 R130 适配文件 basic/MochiLabeledIconButton.kt")
    else:
        ltext = labeled.read_text(encoding="utf-8")
        if "SPDX-License-Identifier: Apache-2.0" not in ltext[:300]:
            failures.append("MochiLabeledIconButton.kt 缺少 Apache-2.0 SPDX 文件头")
        for token in ("public fun MochiLabeledIconButton(", "MochiIconButton(", "MochiButtonDefaults.IconSize", "LocalContentColor"):
            if token not in ltext:
                failures.append(f"MochiLabeledIconButton.kt 缺少 {token}")
    if (MOCHI_SRC / "gesture/SecondaryClick.kt").exists():
        failures.append("expect/actual 的 SecondaryClick.kt 不应留在单平台 Android 工程")
    if not COMPAT.exists():
        failures.append("缺少最小兼容层 QfMochiMainCompat.kt")
    else:
        compat_text = COMPAT.read_text(encoding="utf-8")
        for token in ("qfOpaqueButtonColor", "QfListCardClip", "QfLocalListCardClip", "qfSmoothAlphaMaskGradient", "qfMochiPointerInput"):
            if token not in compat_text:
                failures.append(f"兼容层缺少 {token}")

    if not GALLERY.exists():
        failures.append("MochiGalleryScreen.kt 不存在")
    else:
        src = GALLERY.read_text(encoding="utf-8")
        for token in (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListSection(",
            "MochiListRow(",
            "MochiListButton(",
            "MochiButton(",
            "MochiSwitch(",
            "MochiSlider(",
            "MochiChip(",
            "MochiSegmentedControl(",
            "MochiCheckbox(",
            "MochiStepper(",
            "MochiTextField(",
            "MochiDialog(",
            "MochiToastHost(",
            "MochiPrivacyBox(",
            "MochiTaskProgressCard(",
            "MochiProgressRing(",
            "MochiWavyProgressBar(",
            "MochiIosTheme(",
            "MochiNothingTheme(",
            "MochiLucideIcon(",
            "rememberMochiToastState()",
            "MochiMarkdown(",
            "MochiLoadingButton(",
            "MochiStatRow(",
            "MochiStat(",
            "MochiMessageRow(",
            "MochiMessageBubble(",
            "MochiExpandableText(",
            "MochiLoadMore(",
            "MochiListInputRow(",
            "MochiDateRangeField(",
            "MochiLabeledIconButton(",
            "带标签图标按钮",
            "GalleryMainAdditions(",
        ):
            if token not in src:
                failures.append(f"图册页缺少组件调用 {token}")
        for token in (
            "# Markdown 富文本",
            "## 列表与任务清单",
            "~~删除线~~",
            "- [x] 已完成任务清单",
            "```kotlin",
            "| 能力 | 状态 |",
            "GalleryMarkdownSample",
        ):
            if token not in src:
                failures.append(f"图册页 Markdown 演示缺少内容 {token}")
        for literal in re.findall(r'"([^"\n]*[\u4e00-\u9fff][^"\n]*)"', src):
            if re.search(r"mochi|voyage|彩云", literal, flags=re.IGNORECASE):
                failures.append(f"界面文案含参考品牌名：\"{literal}\"")
        if src.count("{") != src.count("}"):
            failures.append("图册页花括号不平衡")

    need(ROUTES, 'const val MOCHI_GALLERY = "mochi_gallery"', "缺少图册路由常量")
    need(MAIN, "onOpenMochiGallery = { navController.navigateTyped(QfTypedRoute.MochiGallery) }", "MainScreen 未传类型化图册入口")
    need(MAIN, "composable(QfTypedRoute.MochiGallery.route) { MochiGalleryScreen(onBack = { navController.popBackStack() }) }", "MainScreen 未注册类型化图册路由")
    need(SETTINGS, "onOpenMochiGallery: () -> Unit = {}", "SettingsScreen 缺少图册回调参数")
    need(SETTINGS, 'SettingsItem("设计组件图册"', "设置页缺少「设计组件图册」入口")
    need(SETTINGS, "onOpenMochiGallery()", "设置页入口未调用回调")

    need(NOTICES, "R127 官方组件库 mochi-compose 0.7.0", "第三方声明缺少 R127 章节")
    need(NOTICES, "R128 Markdown 富文本子模块源码引入", "第三方声明缺少 R128 章节")
    need(NOTICES, "org.jetbrains:markdown", "第三方声明缺少解析器声明")
    need(NOTICES, "R129 main 分支新增组件源码适配", "第三方声明缺少 R129 章节")
    need(NOTICES, "R130 组件库全量落地", "第三方声明缺少 R130 章节")

    # R130：类型安全路由层 + 设置页/首页组件化
    TYPED = JAVA / "ui/QfTypedRoutes.kt"
    NAV = JAVA / "ui/Navigation.kt"
    HOME = JAVA / "ui/HomeScreen.kt"
    if not TYPED.exists():
        failures.append("缺少类型路由文件 ui/QfTypedRoutes.kt")
    else:
        tsrc = TYPED.read_text(encoding="utf-8")
        for token in (
            "sealed class QfTypedRoute",
            "data object Home : QfTypedRoute(Screen.Home.route)",
            "data object MochiGallery : QfTypedRoute(QfRoutes.MOCHI_GALLERY)",
            "data class LifeTool(",
            "fun fromLegacy(route: String?): QfTypedRoute?",
            "fun NavController.navigateTyped(",
            "fun NavController.navigateRootTabTyped(",
            "navigate(route.route)",
        ):
            if token not in tsrc:
                failures.append(f"QfTypedRoutes.kt 缺少 {token}")
        if tsrc.count("data object ") < 20:
            failures.append("QfTypedRoute 类型路由对象不足 20 个")
    need(MAIN, "startDestination = QfTypedRoute.Home.route", "MainScreen 起始页未用类型路由")
    need(MAIN, "composable(QfTypedRoute.Home.route) { HomeScreen(navController) }", "MainScreen 首页未用类型路由")
    need(MAIN, "composable(QfTypedRoute.Tools.route) { ToolsScreen(navController) }", "MainScreen 工具页未用类型路由")
    need(MAIN, "composable(QfTypedRoute.Records.route) { RecordsScreen(navController) }", "MainScreen 记录页未用类型路由")
    need(MAIN, "composable(QfTypedRoute.Settings.route) { SettingsScreen(", "MainScreen 设置页未用类型路由")
    need(MAIN, "composable(QfTypedRoute.DesignPreview.route)", "MainScreen 设计预览未用类型路由")
    need(MAIN, "composable(QfTypedRoute.MochiGallery.route)", "MainScreen 图册未用类型路由")
    for token in ("composable(Screen.Home.route)", "composable(Screen.Tools.route)", "composable(Screen.Records.route)", "composable(Screen.Settings.route)", "composable(QfRoutes.MOCHI_GALLERY)"):
        if MAIN.exists() and token in MAIN.read_text(encoding="utf-8"):
            failures.append(f"MainScreen 仍残留旧字符串注册：{token}")
    need(NAV, "QfTypedRoute.fromLegacy(route)", "底栏根 Tab 未接类型路由兼容桥")
    need(NAV, "navController.navigateRootTabTyped(typed)", "底栏根 Tab 未调用类型跳转")

    if not HOME.exists():
        failures.append("HomeScreen.kt 不存在")
    else:
        hsrc = HOME.read_text(encoding="utf-8")
        for token in (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
            "MochiLabeledIconButton(",
            "MochiButtonColors(",
            "navigateTyped(QfTypedRoute.Settings)",
            "navigateTyped(QfTypedRoute.GlobalSearch)",
        ):
            if token not in hsrc:
                failures.append(f"HomeScreen 缺少 R130 组件化/类型路由调用：{token}")
        if hsrc.count("{") != hsrc.count("}"):
            failures.append("HomeScreen 花括号不平衡")
    if not SETTINGS.exists():
        failures.append("SettingsScreen.kt 不存在")
    else:
        ssrc = SETTINGS.read_text(encoding="utf-8")
        for token in (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiListRow(",
            "MochiSwitchControl(",
            "MochiTheme.textStyles.navTitle",
            "MochiTheme.textStyles.footnote",
        ):
            if token not in ssrc:
                failures.append(f"SettingsScreen 缺少 R130 组件化调用：{token}")
        if ssrc.count("{") != ssrc.count("}"):
            failures.append("SettingsScreen 花括号不平衡")
    # R131：剩余业务路由全量迁入类型路由层（含参数化路由）
    if TYPED.exists():
        tsrc = TYPED.read_text(encoding="utf-8")
        if tsrc.count("data object ") < 169:
            # R142：删除重复的 Health / Device 路由对象（统一为 ToolHealth / ToolDevice）后为 169 个。
            failures.append("类型路由静态对象不足 169 个")
        for token in ("data class MusicAlbum(", "data class MusicArtist(", "data class OnlinePlaylist(", "data object WidgetCenter"):
            if token not in tsrc:
                failures.append(f"QfTypedRoutes.kt 缺少 R131 对象 {token}")
        for kt in JAVA.rglob("*.kt"):
            ktsrc = kt.read_text(encoding="utf-8")
            if '.navigate("' in ktsrc:
                failures.append(f"R131 仍有字符串字面量跳转：{kt.relative_to(ROOT)}")
    if MAIN.exists():
        msrc = MAIN.read_text(encoding="utf-8")
        if "route = QfRoutes.TOOL_HUB," in msrc:
            failures.append("MainScreen 仍用旧 TOOL_HUB 字符串注册")
        if ".navigate(QfRoutes." in msrc:
            failures.append("MainScreen 仍有旧的常量跳转")
    # R132：第二批页面组件库落地（工具中心 / 工作台 / 收藏 / 记录）
    r132_pages = {
        "ToolsScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
            "MochiListCard(",
        ),
        "WorkbenchScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListSection(",
            "MochiListRow(",
        ),
        "FavoritesScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiListRow(",
        ),
        "RecordsScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiListRow(",
        ),
    }
    for name, tokens in r132_pages.items():
        page = SCREENS / name
        if not page.exists():
            failures.append(f"R132 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R132 {name} 缺少组件调用：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R132 {name} 花括号不平衡")
        if ".navigate(\"" in page_src:
            failures.append(f"R132 {name} 存在字符串字面量跳转")
        if name == "ToolsScreen.kt" and "NativeSurfaceCard" in page_src:
            failures.append("R132 ToolsScreen 仍残留自绘 NativeSurfaceCard")
    need(NOTICES, "R132 第二批页面组件库落地", "第三方声明缺少 R132 章节")
    # R133：第三批页面组件库落地（全局搜索 / 文件工具 / 数据中心 / 诊断中心 / 生活工具入口）
    r133_pages = {
        "GlobalSearchScreen.kt": (
            SCREENS / "GlobalSearchScreen.kt",
            (
                "MochiMaterialTheme(useMochiControls = true)",
                "MochiTextField(",
                "MochiChip(",
                "MochiListCard(",
                "MochiListRow(",
            ),
        ),
        "FileToolsScreen.kt": (
            JAVA / "filetools/FileToolsScreen.kt",
            (
                "MochiMaterialTheme(useMochiControls = true)",
                "MochiListCard(",
                "MochiListRow(",
            ),
        ),
        "DataCenterScreen.kt": (
            SCREENS / "DataCenterScreen.kt",
            (
                "MochiMaterialTheme(useMochiControls = true)",
                "MochiChip(",
                "MochiListCard(",
                "MochiListRow(",
                "MochiListSection(",
            ),
        ),
        "DiagnosticScreen.kt": (
            SCREENS / "DiagnosticScreen.kt",
            (
                "MochiMaterialTheme(useMochiControls = true)",
                "MochiChip(",
                "MochiListCard(",
                "MochiListRow(",
                "MochiListSection(",
            ),
        ),
        "LifeToolsScreen.kt": (
            SCREENS / "LifeToolsScreen.kt",
            (
                "MochiMaterialTheme(useMochiControls = true)",
                "MochiChip(",
                "MochiListCard(",
                "MochiListRow(",
            ),
        ),
    }
    for name, (page, tokens) in r133_pages.items():
        if not page.exists():
            failures.append(f"R133 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R133 {name} 缺少组件调用：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R133 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R133 {name} 存在字符串字面量跳转")
        if name == "LifeToolsScreen.kt":
            # 同文件其余生活工作台屏幕本轮不动，只核对顶层入口函数已清零自绘卡片。
            start = page_src.find("fun LifeToolsScreen(")
            end = page_src.find("@OptIn(ExperimentalMaterial3Api::class)", start + 1)
            scope_src = page_src[start:end] if start >= 0 and end > start else ""
            if not scope_src:
                failures.append("R133 LifeToolsScreen.kt 未找到顶层入口函数边界")
            elif "NativeSurfaceCard" in scope_src:
                failures.append("R133 LifeToolsScreen 入口仍残留自绘 NativeSurfaceCard")
        elif "NativeSurfaceCard" in page_src:
            failures.append(f"R133 {name} 仍残留自绘 NativeSurfaceCard")
    need(NOTICES, "R133 第三批页面组件库落地", "第三方声明缺少 R133 章节")
    # R134：全仓页面组件库化第一批——高频入口六页（备忘 / 待办 / 日期 / 二维码 / 天气 / 时钟）
    r134_pages = {
        "MemoScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
        ),
        "TodoScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiTextField(",
            "MochiChip(",
        ),
        "DateScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
        ),
        "QRCodeScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
        ),
        "WeatherScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
        ),
        "ClockScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiTextField(",
            "MochiChip(",
        ),
    }
    for name, tokens in r134_pages.items():
        page = SCREENS / name
        if not page.exists():
            failures.append(f"R134 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R134 {name} 缺少组件调用：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R134 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R134 {name} 存在字符串字面量跳转")
    need(NOTICES, "R134 全仓页面组件库化第一批", "第三方声明缺少 R134 章节")
    # R135：全仓页面组件库化第二批——文件与文档工具页（预览 / Excel 转 PDF / 文档扫描 / 批处理 / 文件分析）
    filtools = JAVA / "filetools"
    r135_pages = {
        "FilePreviewScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiChip(",
        ),
        "ExcelPdfScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiChip(",
        ),
        "DocScanScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiChip(",
        ),
        "BatchTaskScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
            "MochiTextField(",
        ),
        "FileInsightsScreen.kt": (
            "MochiMaterialTheme(useMochiControls = true)",
            "MochiListCard(",
        ),
    }
    for name, tokens in r135_pages.items():
        page = filtools / name
        if not page.exists():
            failures.append(f"R135 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R135 {name} 缺少组件调用：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R135 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R135 {name} 存在字符串字面量跳转")
        if "NativeSurfaceCard" in page_src:
            failures.append(f"R135 {name} 仍残留自绘 NativeSurfaceCard")
    need(NOTICES, "R135 全仓页面组件库化第二批", "第三方声明缺少 R135 章节")
    # R136：全仓页面组件库化第三批——阅读中心与阅读器（5 个阅读 UI 文件）
    reader_dir = JAVA / "reader"
    r136_pages = {
        "ReaderHubScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField(", "MochiChip("), ("OutlinedTextField(", "FilterChip(")),
        "ReaderSourceCenterScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip("), ("AssistChip(",)),
        "ReaderVisualRuleEditor.kt": (("MochiTextField(",), ("OutlinedTextField(",)),
        "ReaderScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField("), ("OutlinedTextField(",)),
        "ReaderPaginatedSurface.kt": (("MochiTextField(",), ("OutlinedTextField(",)),
    }
    for name, (tokens, forbidden) in r136_pages.items():
        page = reader_dir / name
        if not page.exists():
            failures.append(f"R136 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R136 {name} 缺少组件调用：{token}")
        for token in forbidden:
            if token in page_src:
                failures.append(f"R136 {name} 仍残留旧控件：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R136 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R136 {name} 存在字符串字面量跳转")
    need(NOTICES, "R136 全仓页面组件库化第三批", "第三方声明缺少 R136 章节")
    # R137：全仓页面组件库化第四批——音乐个人/搜索/历史/主题/曲库五页
    media_dir = JAVA / "media"
    r137_pages = {
        "MusicMineScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField("), ("OutlinedTextField(",)),
        "MusicSearchScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField(", "MochiChip("), ("OutlinedTextField(", "FilterChip(")),
        "MusicHistoryScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField(", "MochiChip("), ("OutlinedTextField(", "FilterChip(")),
        "MusicThemeSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField(", "MochiChip("), ("OutlinedTextField(", "FilterChip(")),
        "MusicLibraryScreen.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiTextField(", "MochiChip("), ("OutlinedTextField(", "FilterChip(")),
    }
    for name, (tokens, forbidden) in r137_pages.items():
        page = media_dir / name
        if not page.exists():
            failures.append(f"R137 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R137 {name} 缺少组件调用：{token}")
        for token in forbidden:
            if token in page_src:
                failures.append(f"R137 {name} 仍残留旧控件：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R137 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R137 {name} 存在字符串字面量跳转")
    need(NOTICES, "R137 全仓页面组件库化第四批", "第三方声明缺少 R137 章节")
    # R138：全仓页面组件库化第五批——音乐弹层与导入五页
    r138_pages = {
        "MusicSoundSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip("), ("FilterChip(",)),
        "MusicReminderSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip("), ("FilterChip(",)),
        "MusicLxSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip("), ("FilterChip(",)),
        "MusicTasteSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip("), ("FilterChip(",)),
        "MusicImportSheet.kt": (("MochiMaterialTheme(useMochiControls = true)", "MochiChip(", "MochiTextField("), ("FilterChip(", "OutlinedTextField(")),
    }
    for name, (tokens, forbidden) in r138_pages.items():
        page = media_dir / name
        if not page.exists():
            failures.append(f"R138 页面不存在：{page.relative_to(ROOT)}")
            continue
        page_src = page.read_text(encoding="utf-8")
        for token in tokens:
            if token not in page_src:
                failures.append(f"R138 {name} 缺少组件调用：{token}")
        for token in forbidden:
            if token in page_src:
                failures.append(f"R138 {name} 仍残留旧控件：{token}")
        if page_src.count("{") != page_src.count("}"):
            failures.append(f"R138 {name} 花括号不平衡")
        if '.navigate("' in page_src:
            failures.append(f"R138 {name} 存在字符串字面量跳转")
    need(NOTICES, "R138 全仓页面组件库化第五批", "第三方声明缺少 R138 章节")
    # R139：全仓剩余页面一次性批量迁移（旧控件直调清零，仅保留两个自绘包装函数内部实现）
    direct_pat = re.compile(r"(?<![A-Za-z0-9_.])(NativeSurfaceCard|OutlinedTextField|FilterChip|AssistChip)\(")
    allowed_wrapper = {
        "ui/theme/QfButtons.kt": {"FilterChip"},
        "ui/theme/ThemeComponents.kt": {"NativeSurfaceCard"},
    }
    for kt in sorted(JAVA.rglob("*.kt")):
        rel = kt.relative_to(JAVA).as_posix()
        src = kt.read_text(encoding="utf-8")
        found = [m.group(1) for m in direct_pat.finditer(src)]
        extra = [name for name in found if name not in allowed_wrapper.get(rel, set())]
        if extra:
            failures.append(f"R139 {rel} 仍残留旧控件直调：{', '.join(sorted(set(extra)))}")
    need(NOTICES, "R139 全仓剩余页面一次性迁移", "第三方声明缺少 R139 章节")
    # R140：应用根部全局组件库主题桥（只映射当前 MaterialTheme，不改主题定义/配色/切换）
    main_activity = JAVA / "MainActivity.kt"
    main_src = main_activity.read_text(encoding="utf-8") if main_activity.exists() else ""
    if "MochiMaterialTheme(useMochiControls = true)" not in main_src:
        failures.append("R140 MainActivity 缺少全局 MochiMaterialTheme 主题桥")
    if "import ui.feice.mochi.material3.MochiMaterialTheme" not in main_src:
        failures.append("R140 MainActivity 缺少 MochiMaterialTheme import")
    if main_src.count("{") != main_src.count("}"):
        failures.append("R140 MainActivity 花括号不平衡")
    need(NOTICES, "R140 全局组件库主题桥与 release 打包", "第三方声明缺少 R140 章节")
    for path in (LICENSE, LUCIDE, JB_MARKDOWN_LICENSE):
        if not path.exists() or path.stat().st_size < 400:
            failures.append(f"许可文件缺失或过小：{path.relative_to(ROOT)}")

    if failures:
        print("未通过：")
        for item in failures:
            print(" -", item)
        sys.exit(1)
    print("R127~R140 组件库接入审计通过：7 个官方模块 + 源码 Markdown + main 新增 7 组件 + 标签图标按钮（共 8 组件）/ 图册演示 / 类型路由层 / 设置页、首页、工具中心、工作台、收藏、记录、全局搜索、文件工具、数据中心、诊断中心、生活工具入口、备忘、待办、日期、二维码、天气、时钟、文件预览、Excel 转 PDF、文档扫描、批处理、文件分析、阅读中心与阅读器、音乐个人/搜索/历史/主题/曲库、音效/提醒/自定义音源/口味/导入面板组件化 / 全仓旧控件直调清零 / 根部全局主题桥 / 许可与版本号")


if __name__ == "__main__":
    main()