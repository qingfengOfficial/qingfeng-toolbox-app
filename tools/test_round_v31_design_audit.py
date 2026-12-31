#!/usr/bin/env python3
"""Round v31 static design/usability audit checks (no build, no device)."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


checks: list[tuple[str, bool]] = []


def check(name: str, cond: bool) -> None:
    checks.append((name, bool(cond)))


music_cloud = read("media/MusicCloudScreen.kt")
check("音乐收藏页清除改为图标按钮", "IconButton(onClick = { query = \"\" })" in music_cloud)
check("音乐收藏页取消收藏改为图标按钮", "trailingContent = {\n                                    IconButton(" in music_cloud)
check("音乐收藏页移除 18dp 原始清除点击", ".size(18.dp).clickable { query = \"\" }" not in music_cloud)

music_search = read("media/MusicSearchScreen.kt")
check("音乐搜索历史删除改为 40dp 按钮", "IconButton(\n                                    onClick = { MusicSearchHistory.remove" in music_search)
check("音乐搜索收藏改为 40dp 按钮", "IconButton(\n                onClick = { favorite = MusicFavorites.toggle(context, song) }," in music_search)
check("音乐搜索移除 16dp 原始删除点击", ".size(16.dp).clickable { MusicSearchHistory.remove" not in music_search)

home = read("ui/HomeScreen.kt")
check("首页搜索清除 32→40dp", ".size(40.dp).clip(CircleShape).qfClickable(onClear)" in home)
check("首页收藏 44→48dp", ".size(48.dp).qfClickable(onToggleFavorite)" in home)

quick = read("ui/screens/QuickToolPickerScreen.kt")
check("快捷工具栏移除触控区 36dp", ".align(Alignment.TopEnd).size(36.dp).qfClickable(onRemove)" in quick)

weather = read("ui/screens/WeatherScreenV3.kt")
check("天气城市胶囊高度 40dp", ".height(40.dp)" in weather)
check("天气收藏移除 32dp 触控盒", "Modifier.size(32.dp).clickable(onClick = onRemove)" in weather)

image_viewer = read("imageviewer/ImageViewerScreen.kt")
check("看图器翻页按钮 48dp", ".size(48.dp)\n            .background(Color.Black.copy(alpha = 0.38f), CircleShape)" in image_viewer)

feel = read("feel/FeelLabControls.kt")
check("手感实验室步进按钮 48dp", "Modifier\n            .size(48.dp)\n            .clip(CircleShape)" in feel)

file_browser = read("filetools/FileBrowserScreen.kt")
check("文件浏览器顶栏按钮 40dp", "IconButton(onClick = onBack, modifier = Modifier.size(40.dp))" in file_browser)
check("文件浏览器窗口菜单按钮 40dp", "IconButton(onClick = { showPaneMenu = true }, modifier = Modifier.size(40.dp))" in file_browser)

memo = read("ui/screens/MemoScreen.kt")
check("备忘录底栏三个按钮 40dp", memo.count("modifier = Modifier.size(40.dp)") >= 4)
check("备忘录清单移除 40dp", "checklist = checklist.filterIndexed { i, _ -> i != idx } }, modifier = Modifier.size(40.dp))" in memo)

check("待办删除按钮 40dp", "IconButton(onClick = onDelete, modifier = Modifier.size(40.dp))" in read("ui/screens/TodoScreen.kt"))
check("计算器复制按钮 40dp", "IconButton(onClick = onCopy, modifier = Modifier.size(40.dp))" in read("ui/screens/CalculatorScreen.kt"))
check("颜色复制按钮 40dp", "IconButton(onClick = onCopy, modifier = Modifier.size(40.dp))" in read("ui/screens/ColorScreen.kt"))
check("密钥保管箱隐藏按钮 40dp", "IconButton(onClick = onHide, modifier = Modifier.size(40.dp))" in read("ui/screens/SecretVaultScreen.kt"))

eco = read("media/MusicEcosystemSheet.kt")
check("音源生态删除按钮 40dp", "IconButton(onClick = onDelete, modifier = Modifier.size(40.dp))" in eco)
check("音源生态面板键盘避让", ".imePadding()" in eco)

check("音乐账号面板键盘避让", ".imePadding()" in read("media/MusicAccountCenterSheet.kt"))
check("音源 API 面板键盘避让", ".imePadding()" in read("media/MusicApiSettingsSheet.kt"))

reader = read("reader/ReaderScreen.kt")
check("阅读器正文搜索弹层键盘避让", "navigationBarsPadding()\n                .imePadding()" in reader)
check("阅读器目录搜索条约 44dp", "约 44dp 高的纸面填充" in reader and ".padding(horizontal = 12.dp, vertical = 4.dp)" in reader)
check("阅读器目录搜索清除为 36dp 图标按钮", ".size(36.dp)\n                    .clip(CircleShape)" in reader and "清除章节搜索" in reader)
check("阅读器目录/书签胶囊最小 40dp", ".heightIn(min = 40.dp)\n            .clip(RoundedCornerShape(11.dp))" in reader)
check("正文搜索去掉固定 320dp 高度", "LazyColumn(Modifier.height(320.dp))" not in reader)
check("正文搜索改用最大高度约束", "LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp))" in reader)
check("正文搜索空关键字有空态提示", "输入关键字搜索已载入的正文内容" in reader)
check("正文搜索空关键字不显示计数误导", "if (query.isNotBlank()) {\n                Text(\n                    if (incomplete)" in reader)

settings = read("ui/screens/SettingsScreen.kt")
check("导航自定义弹窗列表最大高度约束", "LazyColumn(\n                    modifier = Modifier.heightIn(max = 320.dp)," in settings)

# 目标文件不应残留我们已修掉的原始小点击模式
check("阅读器搜索条不再有 10sp 清除文字", "\"清除\",\n                fontSize = 10.sp" not in reader)

# 版本冻结
build_gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
app_version = read("core/AppVersion.kt")
check("versionName 保持 2.6", re.search(r"versionName\s*=\s*\"2\.6\"", build_gradle) is not None)
check("versionCode 保持 26", re.search(r"versionCode\s*=\s*26\b", build_gradle) is not None)
check("AppVersion 常量未被改版", "const val NAME = \"2.6\"" in app_version and "const val CODE = 26" in app_version)

# 公告与报告
check("公告追加本轮设计审查条目", "【界面与触控】" in app_version and "全量设计审查" in app_version)
check("更新日志追加本轮设计审查条目", "设计审查与触控／弹层修复" in (ROOT / "CHANGELOG_v2.6.md").read_text(encoding="utf-8"))
report = ROOT / "reports/ROUND287_DESIGN_USABILITY_AUDIT_20261217.md"
report_text = report.read_text(encoding="utf-8")
check("审计报告存在且包含剩余设计债", report.exists() and "仍需后续处理的设计债" in report_text)
check("报告记录增量编译结果", "BUILD SUCCESSFUL in 2m 31s" in report_text)

failed = [name for name, ok in checks if not ok]
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
if failed:
    raise SystemExit(1)