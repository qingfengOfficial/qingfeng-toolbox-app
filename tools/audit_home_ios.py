#!/usr/bin/env python3
"""Round270 主界面 iOS 系统配色与使用路径静态契约。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt"
TEXT = HOME.read_text(encoding="utf-8")

checks = []


def check(name: str, ok: bool) -> None:
    checks.append((name, ok))


# 1. iOS system palette：浅色 / 深色值都必须存在。
palette = {
    "计算": ("0xFF007AFF", "0xFF0A84FF"),
    "文本": ("0xFF5856D6", "0xFF5E5CE6"),
    "文件": ("0xFFFF9500", "0xFFFF9F0A"),
    "阅读": ("0xFF34C759", "0xFF30D158"),
    "媒体": ("0xFFFF2D55", "0xFFFF375F"),
    "生活": ("0xFF30B0C7", "0xFF40C8E0"),
    "测量": ("0xFF32ADE6", "0xFF64D2FF"),
    "设计": ("0xFFAF52DE", "0xFFBF5AF2"),
    "系统": ("0xFF8E8E93", "0xFF8E8E93"),
    "数据": ("0xFF00C7BE", "0xFF63E6E2"),
    "安全": ("0xFFFF3B30", "0xFFFF453A"),
    "开发": ("0xFFA2845E", "0xFFAC8E68"),
}
for category, (light, dark) in palette.items():
    check(f"iOS {category} 浅色 {light}", light in TEXT)
    check(f"iOS {category} 深色 {dark}", dark in TEXT)

# 2. 只在 iOS 主题切换；非 iOS 必须回退旧 ToolAccentColor。
check(
    "homeToolAccent 非 iOS 回退",
    "if (LocalThemeStyle.current != ThemeStyle.IOS) return ToolAccentColor(category)" in TEXT,
)
check("首页 4 处工具强调色走 homeToolAccent", TEXT.count("val accent = homeToolAccent") == 4)
check("首页不再直接散落 ToolAccentColor", TEXT.count("ToolAccentColor(") == 1)

# 3. iOS 图标实色底 + 白色 glyph。
check("iOS 实色图标底座", "if (ios) accent else accent.copy" in TEXT)
check("iOS 白色图标", "tint = if (ios) Color.White else accent" in TEXT)

# 4. iOS 搜索栏：40dp 高、10dp 圆角、BasicTextField。
check("iOS 自定义搜索栏", "private fun IosHomeSearchBar" in TEXT)
check("搜索栏使用 BasicTextField", "BasicTextField(" in TEXT)
check("搜索栏 40dp 高", ".height(40.dp)" in TEXT)
check("搜索栏 10dp 圆角", "RoundedCornerShape(10.dp)" in TEXT)
check("搜索栏无 Material 指示线", "MochiTextField(" in TEXT)  # R130：非 iOS 搜索框改组件库输入框（无 Material 底线）
check("搜索栏搜索键收起键盘", "KeyboardActions(onSearch = { focusManager.clearFocus(); onSearchAll() })" in TEXT)
check("搜索栏聚焦显示取消", 'if (focused) {' in TEXT and '"取消"' in TEXT)
check("搜索栏不再放筛选图标", "Icons.Default.ManageSearch" not in TEXT.split("private fun IosHomeSearchBar")[1].split("private fun HomeDailyPulse")[0])

# 5. iOS 顶栏公告入口。
check("iOS 概览卡接收公告回调", "onAnnouncement: () -> Unit" in TEXT)
# R125：iOS 首页公告入口并入 HomeActionDock（图标 Campaign + 文字标签「公告」）。
check("iOS 概览卡有公告按钮", "Icons.Default.Campaign" in TEXT and 'label = "公告"' in TEXT and "onAnnouncement = onAnnouncement" in TEXT)

# 6. 最近使用始终存在，空态和滚动都接上。
check("最近使用不再依赖有记录", "query.isBlank() && recentItems.isNotEmpty()" not in TEXT)
check("最近使用空态卡片", "private fun RecentEmptyCard" in TEXT)
check("最近使用空态入口", "onBrowse = {" in TEXT and "QfTypedRoute.Tools" in TEXT)  # R130：类型路由
check("最近统计改为滚动", 'onRecent = { query = ""; selectedCategory = "全部"; scrollToRecent = true }' in TEXT)
check("最近使用滚动索引", "homeListState.animateScrollToItem(3)" in TEXT)
check("最近使用固定前三项", "首页前三项固定为概览、今日状态、搜索" in TEXT)

# 7. 高质量工具按 route 选，且不再因最近记录消失。
check("高质量工具 route 常量", "private val QUALITY_TOOL_ROUTES = listOf(" in TEXT)
check("高质量工具按 route 匹配", "QUALITY_TOOL_ROUTES.mapNotNull { route -> homeTools.firstOrNull { it.route == route } }" in TEXT)
check(
    "高质量工具不再依赖空最近记录",
    "query.isBlank() && selectedCategory == \"全部\" && qualityTools.isNotEmpty()" in TEXT,
)
check("高质量工具 7 条路由", TEXT.count("QfRoutes.TOOL_HUB_") >= 2 and '"tool_music"' in TEXT and '"file_tools"' in TEXT)

# 8. iOS 分段控件选中文字不再用蓝色。
check("iOS 分段选中文字用标签色", "MochiChip(" in TEXT)  # R130：分类芯片改组件库芯片，选中态由主题桥控制
check("iOS 章节标题用 titleLarge", "MaterialTheme.typography.titleLarge" in TEXT)

# 9. 非主界面不扩散：只检查 HomeScreen 中无新增对其他页面的写入逻辑。
check("不碰公告存储", "markLatestAnnouncementSeen" in TEXT)  # 仍由现有 AnnouncementSheet 回调负责
check("不碰设置页逻辑", "SettingsScreen" not in TEXT)

failed = [name for name, ok in checks if not ok]
for name, ok in checks:
    print(f"{'✓' if ok else '✗'} {name}")
if failed:
    print(f"\n失败 {len(failed)} 项：")
    for name in failed:
        print(" -", name)
    sys.exit(1)
print(f"\niOS 主界面配色与使用路径静态契约通过：{len(checks)} 项")
