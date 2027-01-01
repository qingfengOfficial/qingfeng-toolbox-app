#!/usr/bin/env python3
"""v80：更新弹窗支持「今日不再提示」，同一版本当天只提示一次。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
P = ROOT / "app/src/main/java/com/toolbox/allinone/update/AutoUpdateDialog.kt"
S = ROOT / "app/src/main/java/com/toolbox/allinone/update/SoftwareUpdateDialog.kt"
auto = P.read_text(encoding="utf-8")
manual = S.read_text(encoding="utf-8")

passed = 0


def check(name: str, ok: bool) -> None:
    global passed
    if not ok:
        raise SystemExit(f"FAIL {name}")
    passed += 1
    print(f"  PASS {name}")


check("提示状态持久化日期键", "KEY_PROMPTED_DATE" in auto and "KEY_SNOOZE_DATE" in auto)
check("今日不再提示状态读写", "fun isSnoozedToday(context: Context)" in auto and "fun snoozeToday(context: Context)" in auto)
block = auto[auto.index("LaunchedEffect(foregroundEntry)"):auto.index("updateInfo?.let")]
check("自动检查先判断今日不再提示", block.index("isSnoozedToday(context)") < block.index("tryBeginAutoCheck()"))
check("同一版本仅当天去重（跨天恢复提醒）",
      'prefs.getString(KEY_PROMPTED_VERSION, null) == version &&' in auto and 'prefs.getString(KEY_PROMPTED_DATE, null) == today()' in auto)
check("标记提示时同时写入日期", ".putString(KEY_PROMPTED_DATE, today())" in auto)
check("自动更新弹窗传入今日不再提示回调", "onSnoozeToday = {" in auto and "updateInfo = null" in auto)
check("弹窗按钮文案今日不再提示", auto.count('Text("今日不再提示")') >= 2)
check("手动更新弹窗也支持今日不再提示并写入状态",
      "onSnoozeToday = {" in manual and "AutoUpdatePromptStore.snoozeToday(context)" in manual)
check("UpdateAvailableDialog 保留默认兼容签名", "onSnoozeToday: (() -> Unit)? = null" in auto)

print(f"\n{passed}/{passed} passed")
