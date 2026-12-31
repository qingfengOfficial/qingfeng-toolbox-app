#!/usr/bin/env python3
"""Round v32 静态回归：网盘解析公告清理、主题自定义增强、通知中心深化。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
YUNX = ROOT / "feature-yunx/src/main/kotlin/com/yunx/app"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

main = read(YUNX / "ui/MainScreen.kt")
check("内嵌网盘跳过公告启动检查", "LaunchedEffect(embeddedInToolbox) { if (!embeddedInToolbox) announcementViewModel.checkStartup() }" in main)
check("网盘顶栏移除公告按钮", "Icons.Outlined.Campaign" not in main)
check("内嵌网盘不显示启动公告弹窗", "if (!embeddedInToolbox) popupAnnouncement?.let" in main)
check("内嵌分支清空公告浮层", "showAnnouncements = false" in main and "announcementDetailId = null" in main)

theme = read(APP / "ui/theme/Theme.kt")
check("主题新增全局字体键", 'const val FONT_FAMILY = "theme_font_family"' in theme)
check("字体键纳入主题监听", "ThemeKeys.FONT_FAMILY" in theme and "remember(style, fontFamilyChoice)" in theme)
check("标题正文标签应用所选字体", "bodyFamily" in theme and "displayFamily" in theme)

codec = read(APP / "ui/theme/ThemeProfileCodec.kt")
check("编解码器提供快照", "fun snapshotValues(context: Context): JSONObject" in codec)
check("编解码器提供统一校验应用", "fun applyValues(context: Context, values: JSONObject)" in codec)
check("导入文件复用统一校验", "applyValues(context, values)" in codec)
check("字体字段受白名单校验", "allowedFontFamilies" in codec and "ThemeKeys.FONT_FAMILY" in codec)
check("颜色/模式/风格/数值范围校验", "自定义主题色无效" in codec and "主题数值越界" in codec)

store = APP / "ui/theme/ThemeProfileStore.kt"
check("主题方案存储文件存在", store.exists())
if store.exists():
    s = read(store)
    check("方案支持列表/保存/应用/删除", all(x in s for x in ["fun list(", "fun save(", "fun apply(", "fun delete("]))
    check("方案数量有上限", "MAX_PROFILES = 12" in s)
    check("同名方案覆盖保存", "equals(clean, ignoreCase = true)" in s)
    check("方案摘要使用中性命名", "圆角卡片" in s and "清朗" in s and "iOS" not in s and "Google" not in s)

studio = read(APP / "ui/screens/ThemeStudioScreen.kt")
check("主题工作室支持全局字体选择", "fontChoice" in studio and "listOf(\"default\", \"sans\", \"serif\", \"mono\")" in studio)
check("应用主题写入字体键", "putString(ThemeKeys.FONT_FAMILY, fontChoice)" in studio)
check("重置预览重置字体", "fontChoice = \"default\"" in studio)
check("壁纸缩略预览异步解码", "private fun WallpaperPreview" in studio and "produceState<ImageBitmap?>" in studio and "inSampleSize" in studio)
check("我的主题方案区域", "我的主题方案" in studio and "ThemeProfileStore.save" in studio and "ThemeProfileStore.apply" in studio and "ThemeProfileStore.delete" in studio)
check("删除方案二次确认", "pendingDeleteProfile" in studio and "确定删除" in studio)
check("页面改用 Snackbar 反馈", "SnackbarHost(snackbarHostState)" in studio and "message?.let" not in studio)
check("新增品牌敏感文案中性化", "iOS 风格" not in studio and "Google 风格" not in studio and "Voyages" not in studio)

notif = read(APP / "ui/screens/NotificationCenterScreen.kt")
check("通知中心支持关键字搜索", "OutlinedTextField" in notif and "trimmedQuery" in notif and "contains(trimmedQuery, ignoreCase = true)" in notif)
check("通知中心支持来源筛选", "featureFilter" in notif and "全部来源" in notif and "LazyRow" in notif)
check("通知中心筛选计数与清除", "筛选出" in notif and "清除筛选" in notif and "重置" in notif)
check("通知中心区分无匹配空态", "没有符合条件的通知" in notif and "暂无通知历史" in notif)
check("清空历史二次确认", "confirmClear" in notif and "AlertDialog" in notif and "此操作不可撤销" in notif)
check("通知操作具备可访问描述与触控尺寸", 'IconButton(onClick = onDelete, modifier = Modifier.size(40.dp))' in notif and 'contentDescription = "可跳转到对应功能"' in notif)

# 公告/版本文档存在性
version = read(APP / "core/AppVersion.kt")
check("更新公告包含本轮说明", "主题方案" in version and "通知中心" in version)
check("版本冻结仍为 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮改动", changelog.exists() and "主题方案" in read(changelog))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)