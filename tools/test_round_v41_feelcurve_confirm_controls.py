#!/usr/bin/env python3
"""v41 设置页 FeelCurve 确认/提交控件静态验收（不编译、不跑 Gradle）。"""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
COMP = SRC / "feel/FeelCurveConfirmControls.kt"
SETTINGS = SRC / "ui/screens/SettingsScreen.kt"

checks = []


def check(name, cond, detail=""):
    checks.append((name, bool(cond), detail))


c = COMP.read_text()
s = SETTINGS.read_text()

check("组件文件存在且包名正确", "package com.toolbox.allinone.feel" in c)
check("导出 QfSlideToConfirmButton", "fun QfSlideToConfirmButton(" in c)
check("导出 QfSubmitButton", "fun QfSubmitButton(" in c)
check("slide 官方默认 0.9/420/52", "distancePercent: Float = 0.9f" in c and "springMs: Int = 420" in c and "height: Dp = 52.dp" in c)
check("slide 手柄直径 height-8 且行程=轨道-手柄-8", "val knob = (height - 8.dp).coerceAtLeast(36.dp)" in c and "trackWidthPx - knobPx - insetPx * 2f" in c and "val inset = 4.dp" in c)
check("slide 回弹曲线 cubic-bezier(.22,1.35,.36,1)", "CubicBezierEasing(0.22f, 1.35f, 0.36f, 1f)" in c)
check("slide 拖过阈值锁定一次确认", "submit && passed && !confirmed" in c and "confirmed = true" in c)
check("slide 提前松手/取消回起点", "settleDrag(submit = true" in c and "settleDrag(submit = false" in c and "x.animateTo(0f" in c)
check("slide 键盘 End/Right 提交、Home/Escape 复位", all(k in c for k in ("Key.DirectionRight, Key.MoveEnd", "Key.MoveHome, Key.Escape", "confirmFromKeyboard()")))
check("slide 确认停留 1600ms 后复位", "delay(1600)" in c)
check("slide 动效关闭直接吸附", "x.snapTo(travelPx)" in c and "x.snapTo(0f)" in c)
check("slide 进度底 scaleX 不改变 width", "scaleX = ((insetPx * 2f + knobPx + displayedX()) / trackWidthPx)" in c and "TransformOrigin(0f, 0.5f)" in c)
check("slide 手柄具备焦点环与语义", "Modifier.border(2.dp, focusColor, CircleShape)" in c and "role = Role.Button" in c and 'contentDescription = "滑动确认手柄：$label"' in c)
check("slide 支持触觉反馈", "HapticFeedbackType.LongPress" in c and "currentOnConfirm()" in c)
check("slide 无 width/height 动画", "animateDpAsState" not in c and "animateContentSize" not in c)

check("submit 官方默认 300/280/460/900/breathe", all(k in c for k in ("shrinkMs: Int = 300", "checkMs: Int = 280", "bounceMs: Int = 460", "successMs: Int = 900", "breathe: Boolean = true")))
check("submit 固定盒 236x54 且半径 27", "width: Dp = 236.dp" in c and "height: Dp = 54.dp" in c and "RoundedCornerShape(27.dp)" in c)
check("submit 默认 5 态", "private enum class QfSubmitPhase { Idle, Shrinking, Loading, Success, Error }" in c)
check("submit 真实异步 onSubmit 且每轮锁定时长", "onSubmit: suspend () -> Boolean" in c and "activeCheckMs = checkMs.coerceIn(160, 480)" in c and "activeBounceMs = bounceMs.coerceIn(240, 700)" in c and "activeBreathe = breathe" in c)
check("submit 固定 760ms 加载窗", "val remain = 760L - elapsedMs" in c and "if (remain > 0L) delay(remain)" in c)
check("submit 每轮只发一次请求且异常回失败", "if (!enabled || phase != QfSubmitPhase.Idle) return" in c and "catch (_: Throwable)" in c and "catch (cancel: CancellationException)" in c and "throw cancel" in c)
check("submit 标签收起至 opacity 0 / scale 0.82 时长 shrinkMs", "targetValue = if (phase == QfSubmitPhase.Idle) 1f else 0f" in c and "targetValue = if (phase == QfSubmitPhase.Idle) 1f else 0.82f" in c)
check("submit 加载环 900ms 线性旋转", "tween(durationMillis = 900, easing = LinearEasing)" in c and "RepeatMode.Restart" in c)
check("submit 呼吸 1.055 且可关闭", "targetValue = if (breathe) 1.055f else 1f" in c and "targetValue = if (breathe) 0.72f else 1f" in c)
check("submit 对勾路径官方 viewBox 24", "Offset(5.2f * sx, 12.4f * sy)" in c and "Offset(9.9f * sx, 17.1f * sy)" in c and "Offset(18.8f * sx, 7.4f * sy)" in c)
check("submit 失败叉号官方路径", "Offset(7f * sx, 7f * sy)" in c and "Offset(17f * sx, 17f * sy)" in c and "Offset(17f * sx, 7f * sy)" in c and "Offset(7f * sx, 17f * sy)" in c)
check("submit 成功回落弹 [1,1.05,1] 且不超过成功停留", "1.05f at (bounceDuration * 0.5f).toInt()" in c and "min(activeBounceMs.coerceIn(240, 700), successMs.coerceIn(600, 1400))" in c)
check("submit 成功/失败停留后复位并只回调一次", "delay((if (result) roundSuccess else 900).toLong())" in c and "phase = QfSubmitPhase.Idle" in c and "if (result) latestOnSuccessFinished()" in c)
check("submit 成功绿/失败红语义色", "Color(0xFF16A34A)" in c and "QfSubmitPhase.Error -> errorContainer" in c)
check("submit 键盘/焦点/语义完整", "role = Role.Button" in c and "contentDescription = statusText" in c and "liveRegion = LiveRegionMode.Polite" in c and "Modifier.border(2.dp, colors.onSurface, shape)" in c and "indication = null" in c)
check("submit 运行期间不以 disabled 当阶段守卫", "enabled = enabled," in c and "if (!enabled) disabled()" in c)
check("submit 动效关闭直接静态终态", "if (motionEnabled) {" in c and "checkProgress.snapTo(1f)" in c and "else if" not in c and "QfSubmitPhase.Shrinking else QfSubmitPhase.Loading" in c)
check("submit 卸载自动取消协程无外部监听", "rememberCoroutineScope()" in c and "window" not in c.lower() and "document" not in c.lower())
check("新组件无 TODO/any/console/旧动画库", all(t not in c for t in ("TODO", " as any", ": any", "console.log", "GSAP")))
check("新组件无 width/height 动画", "animateDpAsState" not in c and "animateContentSize" not in c)
check("新组件花括号/圆括号配平", c.count("{") == c.count("}") and c.count("(") == c.count(")"), f"{{={c.count('{')}/{c.count('}')} (={c.count('(')}/{c.count(')')}")

# ---- SettingsScreen 接入 ----
check("设置页引入两个新组件", "import com.toolbox.allinone.feel.QfSlideToConfirmButton" in s and "import com.toolbox.allinone.feel.QfSubmitButton" in s)
check("恢复默认对话框改用滑动确认", all(k in s for k in (
    "QfSlideToConfirmButton(",
    'label = "向右滑动恢复默认"',
    "confirmButton = {},",
    "SettingsTransfer.resetDefaults(prefs)",
    'WeatherUnits.setWindUnit(context, "kmh")',
)))
check("恢复默认保留说明文案与取消按钮", "将重置主题与外观、底部导航、动效、天气单位、通知与触觉开关、红外设置和工具布局。不会删除备忘录、闹钟、城市、书架、API Key 或其他个人数据。" in s)
check("API Key 保存改用 QfSubmitButton", all(k in s for k in (
    'label = "保存",',
    "onSubmit = {",
    "val saved = withContext(Dispatchers.IO) {",
    "SecureVaultStore.remove(context, WeatherProviderSettingsStore.KEY_QWEATHER)",
    "SecureVaultStore.put(context, WeatherProviderSettingsStore.KEY_QWEATHER, value)",
    "onStart = { apiKeyError = null },",
    'if (!ok) apiKeyError = "保存失败，请重试"',
    "onSuccessFinished = { apiKeyDialog = false },",
)))
check("API Key 真实失败态提示且可重试", "var apiKeyError by remember { mutableStateOf<String?>(null) }" in s and "apiKeyError?.let { errorText ->" in s and "color = MaterialTheme.colorScheme.error" in s)
check("API Key 成功/移除消息保留", 'message = "和风天气 Key 已移除"' in s and 'message = "和风天气 Key 已独立加密保存"' in s and 'apiKey = ""' in s)
check("API Key 对话框 confirmButton 为空、保留取消", 'confirmButton = {}, dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { apiKeyDialog = false }) { Text("取消") } })' in s)
check("保留 TextButton 全部接入 ripple（12 个）", len([m.start() for m in re.finditer(r"\bTextButton\(", s)]) == 12 and all("feelClickRipple" in s[m.start():m.start() + 220] for m in re.finditer(r"\bTextButton\(", s)))
check("旧契约 token 未破坏", all(k in s for k in ("SettingsChoiceDialog(", "pendingImport?.let { plan ->", "showResetDialog = true", "SettingsTransfer.export(prefs, currentVersion)", "SettingsTransfer.parse(text)", 'Text("确定清除")')))
check("设置页未引入外部弹窗/页面级监听", "Window." not in s and "LocalView" not in s)

ok = sum(1 for _, c_, _ in checks if c_)
for name, passed, detail in checks:
    print(("PASS" if passed else "FAIL"), name, (f" [{detail}]" if detail else ""))
print(f"\n{ok}/{len(checks)} passed")
raise SystemExit(0 if ok == len(checks) else 1)
