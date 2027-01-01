#!/usr/bin/env python3
"""v79：暖纸圆角补齐首页覆盖、自动更新弹窗去重、设置日志页 UI 重做。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (JAVA / rel).read_text(encoding="utf-8")


passed = 0


def check(name: str, ok: bool) -> None:
    global passed
    if not ok:
        raise SystemExit(f"FAIL {name}")
    passed += 1
    print(f"  PASS {name}")


home = read("ui/HomeScreen.kt")
check("暖纸首页大卡 28dp", "voyage -> RoundedCornerShape(28.dp)" in home)
check("暖纸首页普通卡 24dp", "voyage -> RoundedCornerShape(24.dp)" in home)
check("暖纸首页控件/图标底 16dp", home.count("voyage -> RoundedCornerShape(16.dp)") >= 2)
check("暖纸搜索框 28dp", "ThemeStyle.VOYAGE -> RoundedCornerShape(28.dp)" in home)
check("暖纸 Hero 30dp", "voyage -> RoundedCornerShape(30.dp)" in home)
check("主界面悬浮任务条暖纸 24dp",
      "ThemeStyle.VOYAGE -> RoundedCornerShape(24.dp)" in read("ui/MainScreen.kt"))

auto = read("update/AutoUpdateDialog.kt")
check("自动更新使用进程级 AtomicBoolean 闸门",
      "object AutoUpdateCheckSession" in auto and "AtomicBoolean(false)" in auto and "tryBeginAutoCheck()" in auto)
check("自动更新提示状态仅保存今日不再提示日期",
      "object AutoUpdatePromptStore" in auto and "KEY_SNOOZE_DATE" in auto and "getSharedPreferences" in auto and "KEY_PROMPTED_VERSION" not in auto)
check("自动更新随首屏启动且进程内只检查一次",
      "LaunchedEffect(Unit)" in auto and "AutoUpdateCheckSession.tryBeginAutoCheck()" in auto and "foregroundEntry" not in auto)
check("自动更新检查使用直连 GitHub API（不走加速镜像）",
      "listOf(API_LATEST)" in read("update/Updater.kt") and "ExecutorCompletionService" not in read("update/Updater.kt"))
check("自动更新有可用版本直接展示", "updateInfo = result.info" in auto and "AutoUpdatePromptStore.markPrompted" not in auto)
check("删除旧的进程内 promptedVersion remember", "var promptedVersion" not in auto)

log = read("ui/screens/LogConsoleScreen.kt")
check("日志控制台改为带副标题顶栏", "QfTopAppBarBack(" in log and "本机实时诊断 · 数据不会上传" in log)
check("日志控制台顶部工作台卡片与操作胶囊", "LogActionPill(" in log and "实时跟随中" in log and "已暂停跟随" in log)
check("日志控制台胶囊分类标签", "tabTitles.forEachIndexed" in log and "QfShape.capsule" in log)
check("日志控制台不再用黑色遮罩硬编码", "Color(0x66000000)" not in log)
check("应用日志改为圆角卡片行并区分深浅色", "private fun AppLogRow(entry: LogEntry, dark: Boolean)" in log and "levelColor(entry.level, dark)" in log)
check("分析页加入指标卡", "AnalysisMetric(" in log and "高频 Tag" in log)
check("设备页报告放入主题圆角卡", "QfLog.environmentReport(context)" in log and "SelectionContainer" in log)

err = read("ui/screens/ErrorLogScreen.kt")
check("错误日志页新增统计指标条", "DiagnosticStatTile(" in err and "崩溃" in err and "警告" in err)
check("错误日志搜索框与徽标走主题胶囊", "shape = QfShape.capsule" in err and "private fun LogBadge" in err)

print(f"\n{passed}/{passed} passed")
