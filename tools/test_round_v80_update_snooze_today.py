#!/usr/bin/env python3
"""v80：更新弹窗支持「今日不再提示」；仅在用户主动选择后当天静默，冷启动仍会正常检测提示。"""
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


check("提示状态仅持久化今日不再提示日期键", "KEY_SNOOZE_DATE" in auto and "KEY_PROMPTED_DATE" not in auto and "KEY_PROMPTED_VERSION" not in auto)
check("今日不再提示绑定安装包时间戳（安装新包后重新提示）",
      "KEY_SNOOZE_BUILD_TIME" in auto and ".lastUpdateTime" in auto and "getLong(KEY_SNOOZE_BUILD_TIME, -1L) == buildTime(context)" in auto)
check("今日不再提示状态读写", "fun isSnoozedToday(context: Context)" in auto and "fun snoozeToday(context: Context)" in auto)
block = auto[auto.index("LaunchedEffect(foregroundEntry)"):auto.index("updateInfo?.let")]
check("自动检查先判断今日不再提示", block.index("isSnoozedToday(context)") < block.index("tryBeginAutoCheck()"))
check("有更新直接展示，不被“今天已弹过”拦截",
      "UpdateCheckResult.Available" in block and "updateInfo = result.info" in block and "wasPrompted" not in block)
check("不再持久化同日已提示去重", "wasPrompted" not in auto and "markPrompted" not in auto)
check("自动更新弹窗传入今日不再提示回调", "onSnoozeToday = {" in auto and "updateInfo = null" in auto)
check("弹窗按钮文案今日不再提示", auto.count('Text("今日不再提示")') >= 2)
check("手动更新弹窗也支持今日不再提示并写入状态",
      "onSnoozeToday = {" in manual and "AutoUpdatePromptStore.snoozeToday(context)" in manual)
check("UpdateAvailableDialog 保留默认兼容签名", "onSnoozeToday: (() -> Unit)? = null" in auto)

print(f"\n{passed}/{passed} passed")
