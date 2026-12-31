#!/usr/bin/env python3
"""Round v38k 静态回归：设置信息架构重构、命名主题色板与文件浏览器视觉/书签/双栏增强。"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

settings = read("ui/screens/SettingsScreen.kt")
theme = read("ui/theme/Theme.kt")
picker = read("ui/theme/ThemePalettePicker.kt")
studio = read("ui/screens/ThemeStudioScreen.kt")
browser = read("filetools/FileBrowserScreen.kt")
visuals = read("filetools/FileBrowserVisuals.kt")
version = read("core/AppVersion.kt")
changelog_path = ROOT / "CHANGELOG_v2.6.md"
changelog = changelog_path.read_text(encoding="utf-8") if changelog_path.exists() else ""
unit_visuals = ROOT / "app/src/test/java/com/toolbox/allinone/filetools/FileBrowserVisualsTest.kt"
unit_palette = ROOT / "app/src/test/java/com/toolbox/allinone/ui/theme/ThemePaletteTest.kt"

# A. 设置信息架构
check("设置页定义根页与六个二级子页枚举", all(x in settings for x in [
    'ROOT("", "")', 'APPEARANCE("主题与外观"', 'WEATHER("天气设置"', 'INFRARED("红外遥控"',
    'CLEANUP("清理与重置"', 'SYSTEM("诊断与工具"', 'ABOUT("关于与作者"'
]))
root_groups = ['SettingsSection("常用与外观"', 'SettingsSection("通知与交互"', 'SettingsSection("工具与权限"', 'SettingsSection("数据与安全"', 'SettingsSection("系统与关于"']
root_pos = [settings.find(m) for m in root_groups]
check("设置根页按五组顺序渲染", all(p >= 0 for p in root_pos) and root_pos == sorted(root_pos))
check("旧单页低频分组不再作为根页标题", 'SettingsSection("安全与凭据"' not in settings and 'SettingsSection("数据与备份"' not in settings and 'SettingsSection("公告与更新"' not in settings)
check("二级页提供返回顶栏与系统返回键", "SettingsSubpageHeader(" in settings and "Icons.Default.ArrowBack" in settings and "BackHandler(enabled = currentPage != SettingsPage.ROOT) { currentPage = SettingsPage.ROOT }" in settings)
check("九个低频入口跳转二级页", all(x in settings for x in [
    'currentPage = SettingsPage.APPEARANCE', 'currentPage = SettingsPage.WEATHER', 'currentPage = SettingsPage.INFRARED',
    'currentPage = SettingsPage.CLEANUP', 'currentPage = SettingsPage.SYSTEM', 'currentPage = SettingsPage.ABOUT'
]) and settings.count('currentPage = SettingsPage.') >= 8)
check("根页保留高频主题预览与主题工作室", 'ThemePreviewCard(style = themeStyle)' in settings and 'SettingsItem("主题工作室"' in settings and 'SettingsItem("更多外观设置"' in settings)
check("根页系统与关于可直接公告/开源/检查更新", all(x in settings for x in ['SettingsItem("版本公告"', 'SettingsItem("检查更新"', 'SettingsItem("源码参考与使用"', 'SettingsItem("诊断与工具"', 'SettingsItem("关于与作者"']))
check("全部既有设置项仍可到达", all(x in settings for x in [
    "系统动态取色", "纯黑 AMOLED", "控件圆角", "页面转场动画", "底部导航样式", "自定义导航模块", "设计规范预览",
    "通知开关", "通知历史", "自动化中心", "通知聚合中心", "触觉反馈", "温度单位", "风速单位", "自动刷新天气",
    "和风天气独立 API Key", "密钥保管箱", "全局权限管理", "红外发射震动", "长按连发间隔", "红外码日志",
    "在线码库自动更新", "红外遥控模块", "应用数据备份与恢复", "导出设置", "导入设置", "数据中心",
    "清除天气缓存", "清除备忘录", "恢复默认设置", "诊断中心", "日志控制台（catlog）", "错误与诊断日志",
    "网络诊断", "API 调试器", "设备与系统信息", "作者主页", "GitHub 主页"
]))
check("关于区仍位于作者区之前", settings.index('SettingsSection("关于清风工具箱"') < settings.index('SettingsSection("作者"'))
check("设置子页保留数据清理确认逻辑", all(x in settings for x in ["pendingImport", "showResetDialog", "AppContainer.from(context).memo.clearAll()", 'putBoolean("memo_seeded", true)', "SettingsTransfer.export(prefs, currentVersion)", "SettingsTransfer.parse(text)"]))
check("二级页间共用原有对话框与 toast 状态", "checkUpdateNow()" in settings and "Updater.checkDetailed(currentVersion)" in settings and "installedIsNewerThanPublished" in settings)

# B. Preference 化视觉
check("分组标题为主题色小标题并带说明与色条", 'color = MaterialTheme.colorScheme.primary' in settings and 'letterSpacing = 0.4.sp' in settings and 'size(width = 3.dp, height = 13.dp)' in settings)
check("设置卡片使用轻量描边表面替代重阴影卡片", 'fun SettingsCard(content: @Composable ColumnScope.() -> Unit)' in settings and 'shape = RoundedCornerShape(18.dp)' in settings and 'color = MaterialTheme.colorScheme.surfaceContainerLow' in settings and 'ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))' not in settings.split('fun SettingsCard')[1].split('fun SettingsItem')[0])
check("设置项标题正文增大且摘要最多两行", 'style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium' in settings and 'maxLines = 2' in settings and 'lineHeight = 16.sp' in settings)
check("开关行右置且使用统一 QfSwitch", 'QfSwitch(checked = checked, onCheckedChange = onCheckedChange)' in settings)
check("通栏分隔线按文字起始位置缩进", 'start = 62.dp, end = 14.dp' in settings and 'thickness = 0.6.dp' in settings)

# C. 命名标准配色 + 柔和取色
check("主题调色板包含标准配色与柔和取色分组", 'enum class ThemePaletteGroup(val label: String)' in theme and 'STANDARD("标准配色")' in theme and 'SOFT("柔和取色")' in theme)
preset_ids = re.findall(r'ThemePreset\("([^"]+)"', theme.split('val ThemePresets = listOf(')[1].split('\n)')[0])
soft_count = theme.split('val ThemePresets = listOf(')[1].split('\n)')[0].count('ThemePaletteGroup.SOFT')
check("命名配色为 15 套标准色 + 3 套柔和取色", len(preset_ids) == 18 and soft_count == 3 and len(set(preset_ids)) == 18)
check("旧版八个配色 id 保持兼容", all(x in preset_ids for x in ["cyan", "blue", "green", "purple", "orange", "red", "pink", "slate"]))
check("配色选择器为三列圆角药丸色块并显示选中勾", 'columns: Int = 3' in picker and 'chunked(safeColumns)' in picker and 'RoundedCornerShape(13.dp)' in picker and 'Icons.Default.Check' in picker and 'height(40.dp)' in picker)
check("设置主题弹窗与主题工作室都接入新配色选择器", settings.count("ThemePalettePicker(") == 1 and studio.count("ThemePalettePicker(") == 1 and 'ThemePresets.chunked(4)' not in settings and 'ThemePresets.chunked(4)' not in studio)
check("自定义 HEX 与保存方案逻辑保留", "输入自定义 HEX 颜色" in settings and "自定义 HEX" in studio and "ThemeProfileStore" in studio)
check("界面文案不出现参考产品/取色品牌名", not any(x in settings + theme + picker + studio + browser for x in ["莫奈", "Monet", "MeloX", "Moodist", "MT 管理器", "MT管理器", "MT 式"]) and "MT" not in browser)

# D. 文件浏览器增强
check("文件类型分类器覆盖十类并统一角标映射", all(x in visuals for x in ["DIRECTORY, IMAGE, VIDEO, AUDIO, ARCHIVE, APK, DOCUMENT, CODE, FONT, OTHER", "classifyBrowserFile", "BrowserBookmark", "MAX_BOOKMARKS"]))
check("图标统一圆角深色底托与类型角标", "tileBackground" in browser and "RoundedCornerShape(11.dp)" in browser and "visual.badgeColor" in browser and "Alignment.BottomEnd" in browser and "size * 0.46f" in browser)
check("图标按类型着色且图片缩略图保留回落", all(x in browser for x in ["BrowserFileCategory.IMAGE -> BrowserVisual", "BrowserFileCategory.VIDEO ->", "BrowserFileCategory.AUDIO ->", "BrowserFileCategory.ARCHIVE ->", "BrowserFileCategory.APK ->", "SubcomposeAsyncImage", "contentScale = ContentScale.Crop"]))
check("双栏/单栏切换并持久化", 'var dualPane' in browser and 'getBoolean("dual_pane", true)' in browser and 'putBoolean("dual_pane", dualPane)' in browser and 'if (dualPane || activePane == PaneId.LEFT)' in browser and 'if (dualPane || activePane == PaneId.RIGHT)' in browser and 'toggleDualPane()' in browser)
check("单栏模式可切换左右窗口", 'if (!dualPane)' in browser and 'contentDescription = "切换左右窗口"' in browser and 'activePane = if (activePane == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT' in browser)
check("底部栏上滑手势打开书签面板", 'detectVerticalDragGestures' in browser and 'dragDistance < -24f' in browser and 'onDragEnd' in browser and '上滑或点击查看目录书签' in browser and '上滑或点击添加目录书签' in browser)
check("上滑书签面板支持收藏/跳转/移除", 'ModalBottomSheet(onDismissRequest = { showBookmarks = false })' in browser and 'Text("目录书签"' in browser and 'addBookmark(' in browser and 'removeBookmark(' in browser and 'openBookmark(' in browser)
check("书签持久化与目录可访问性校验", 'bookmarks_v1' in browser and 'encodeBrowserBookmarks' in browser and 'decodeBrowserBookmarks' in browser and 'documentForBookmark' in browser and '书签目录不可访问' in browser)
check("底部工具栏留白可循环调节并持久化", 'bottom_toolbar_inset_dp' in browser and 'cycleBrowserBottomInset(bottomInsetDp)' in browser and 'padding(bottom = bottomInsetDp.coerceIn(0, 32).dp)' in browser and '底部栏留白' in browser)
check("原有复制/移动/解压安全约束保持完整", all(x in browser for x in ["MAX_COPY_ENTRIES", "MAX_COPY_BYTES", "MAX_COPY_DEPTH", "isSameOrDescendant", "extractArchive", "复制总大小超过 2 GB 上限"]))
check("本轮新增纯 JVM 单元测试文件存在", unit_visuals.exists() and unit_palette.exists() and "class FileBrowserVisualsTest" in unit_visuals.read_text(encoding="utf-8") and "class ThemePaletteTest" in unit_palette.read_text(encoding="utf-8"))
check("版本冻结保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
check("版本公告记录本轮设置/配色/文件浏览增强", "设置页重构为五个一级分组" in version and "15 套命名标准配色" in version and "目录书签面板" in version)
check("CHANGELOG 记录 Round v38k", "Round v38k" in changelog)

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)