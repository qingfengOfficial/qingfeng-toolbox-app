#!/usr/bin/env python3
"""v40 设置页 FeelCurve 其余按键接入静态验收（不编译、不跑 Gradle）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
COMP = SRC / "feel/FeelCurveActionButtons.kt"
SETTINGS = SRC / "ui/screens/SettingsScreen.kt"

checks = []


def check(name, cond, detail=""):
    checks.append((name, bool(cond), detail))


c = COMP.read_text()
s = SETTINGS.read_text()

# ---- 新组件文件 ----
check("组件文件存在且声明包名", "package com.toolbox.allinone.feel" in c)
check("暴露 feelClickRipple 修饰符", "fun Modifier.feelClickRipple(" in c)
check("click-ripple 默认 220dp/320ms", "diameter: Dp = 220.dp" in c and "durationMs: Int = 320" in c)
check("click-ripple 透明度 0.65 线性衰减", "0.65f * (1f - progress)" in c)
check("click-ripple 在 Initial 通道观察 Press", "awaitPointerEvent(PointerEventPass.Initial)" in c and "PointerEventType.Press" in c)
check("click-ripple 键盘四键从中心触发", all(k in c for k in ("Key.Enter", "Key.Spacebar", "Key.NumPadEnter", "Key.DirectionCenter")))
check("click-ripple 不消费按键事件", "return false" not in c.split("onPreviewKeyEvent")[1].split(".pointerInput")[0] or False)
check("click-ripple 圆形裁切到 shape", "clipPath(clip)" in c and "addOutline(" in c)
check("click-ripple 动效关闭时不绘制", "if (!motionEnabled || progress <= 0f" in c)
check("click-ripple 直径/时长有边界", "durationMs.coerceIn(100, 1200)" in c)

check("暴露 QfMovingBorderButton", "fun QfMovingBorderButton(" in c)
check("moving-border 官方默认 3s/3dp/12dp", "shape: Shape = RoundedCornerShape(12.dp)" in c and "thickness: Dp = 3.dp" in c and "speedSeconds: Float = 3f" in c)
check("moving-border 使用 sweepGradient 光束", "Brush.sweepGradient(beamColors, center = center)" in c)
check("moving-border 仅旋转绘制", "rotate(degrees = if (motionEnabled) rotation.value else 0f, pivot = center)" in c)
check("moving-border 动画仅绕行 360 度", "rotation.animateTo(start + 360f" in c and "LinearEasing" in c)
check("moving-border 按下 scale 0.97", "0.97f" in c and "scaleX = pressScale" in c and "scaleY = pressScale" in c)
check("moving-border 焦点环 2dp", "Modifier.border(2.dp, colors.primary.copy(alpha = 0.92f), shape)" in c)
check("moving-border 内层主题面板渐变", "Brush.verticalGradient(colors = listOf(colors.surface, colors.surfaceVariant))" in c)
check("moving-border 禁用 Material 默认水波纹", "indication = null" in c)
check("moving-border 具备 Button 角色与语义", "role = Role.Button" in c and "semantics(mergeDescendants = true)" in c)
check("moving-border 悬停/聚焦/按下才点亮", "enabled && (hovered || focused || pressed)" in c)
check("moving-border 自带 ripple 且受 enabled 控制", ".feelClickRipple(shape = shape, color = colors.primary, enabled = enabled)" in c)
check("moving-border 关闭动效静态降级", "if (!motionEnabled || !active) return@LaunchedEffect" in c and "tween(durationMillis = if (motionEnabled) 90 else 0)" in c)
check("组件无禁用绘制/库", all(t not in c for t in ("android.graphics.Canvas", "androidx.compose.foundation.Canvas", "SVGRenderer", "GSAP")))
check("组件无 TODO/any/console", all(t not in c for t in ("TODO", " as any", ": any", "console.log")))
check("组件无 width/height 动画", "animateDpAsState" not in c and "animateContentSize" not in c)
check("组件无 matchParentSize 非法导入", "layout.matchParentSize" not in c)
check("新组件文件花括号/圆括号配平", c.count("{") == c.count("}") and c.count("(") == c.count(")"), f"{{={c.count('{')}/{c.count('}')} (={c.count('(')}/{c.count(')')}")

# ---- SettingsScreen 接入 ----
check("引入 feelClickRipple/Hold/QfCopy/QfButtonDefaults，不再在设置页接入流光按钮", all(
    k in s for k in (
        "import com.toolbox.allinone.feel.feelClickRipple",
        "import com.toolbox.allinone.feel.HoldToConfirmButton",
        "import com.toolbox.allinone.feel.QfCopyButtonStyle",
        "import com.toolbox.allinone.feel.QfCopyConfirmButton",
        "import com.toolbox.allinone.ui.theme.QfButtonDefaults",
    )
) and "QfMovingBorderButton" not in s)
check("软件更新（v68/v69 统一主题）使用主题形状与默认 tonal 色的 FilledTonalButton", all(
    k in s for k in (
        "FilledTonalButton(",
        "onClick = { showSoftwareUpdate = true }",
        "shape = QfButtonDefaults.shape,",
        "contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)",
        "Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(17.dp))",
        'Text(\n                                "软件更新"',
    )
) and "filledTonalButtonColors" not in s)
check("已无未包装的旧 Button 调用/别名", "import com.toolbox.allinone.ui.theme.QfButton as Button" not in s and "\n                        Button(" not in s)
ripple_calls = s.count("feelClickRipple(")
check("设置页 ripple 接入 ≥ 15 处", ripple_calls >= 15, f"count={ripple_calls}")
check("版本公告/源码参考/作者/GitHub 按钮接入 ripple 并统一主题形状", all(
    k in s for k in (
        "modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),\n                            shape = QfButtonDefaults.outlinedShape,\n                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),\n                        ) {\n                            Icon(Icons.Default.Campaign",
        "modifier = Modifier.fillMaxWidth().padding(top = 6.dp).feelClickRipple(shape = QfButtonDefaults.outlinedShape),",
        "modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),\n                            shape = QfButtonDefaults.outlinedShape,\n                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),\n                        ) {\n                            Icon(Icons.Default.Person",
        "modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),\n                            shape = QfButtonDefaults.outlinedShape,\n                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),\n                        ) {\n                            Icon(Icons.Default.Code",
    )
))
check("HEX 颜色按钮保留 outlinedShape 并接入 ripple", "Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.outlinedShape)" in s and "shape = QfButtonDefaults.outlinedShape" in s)
import re
text_buttons = [m.start() for m in re.finditer(r"\bTextButton\(", s)]
text_with_ripple = [i for i in text_buttons if "feelClickRipple" in s[i:i + 220]]
check("所有保留 TextButton 都接入 ripple（API Key 保存已升为 QfSubmitButton）", len(text_buttons) == len(text_with_ripple) and len(text_buttons) == 12, f"{len(text_with_ripple)}/{len(text_buttons)}")
check("TextButton 无重复 modifier", "feelClickRipple(shape = QfButtonDefaults.textShape), \n                        modifier" not in s and s.count("feelClickRipple(shape = QfButtonDefaults.textShape),\n                        modifier") == 0)

check("备忘录清除接入 HoldToConfirmButton", all(
    k in s for k in (
        'HoldToConfirmButton(\n                        label = if (clearBusy) "清除中…" else "长按清除备忘录",',
        "enabled = !clearBusy,",
        "AppContainer.from(context).memo.clearAll()",
        'putString("memo_items", "[]").putBoolean("memo_seeded", true)',
    )
))
check("恢复默认接入 QfSlideToConfirmButton（v41 升级）", all(
    k in s for k in (
        'QfSlideToConfirmButton(',
        'label = "向右滑动恢复默认"',
        "SettingsTransfer.resetDefaults(prefs)",
        'WeatherUnits.setWindUnit(context, "kmh")',
    )
))
check("天气缓存仍为确认 TextButton + ripple", "Text(\"确定清除\")" in s and "weather_map_cache" in s)
check("调试环境复制接入 QfCopyConfirmButton", all(
    k in s for k in (
        "onCopy: () -> Boolean,",
        "val copied = clipboard?.let { cm ->",
        "runCatching { cm.setPrimaryClip(",
        "QfCopyConfirmButton(\n                text = \"复制环境信息\",\n                onCopy = onCopy,\n                copiedText = \"环境信息已复制\",",
        "style = QfCopyButtonStyle.Outlined,",
        "if (copied) \"运行环境已复制\" else \"无法访问剪贴板\"",
    )
))
check("旧契约：作者入口完整（反馈入口 v68 已统一为 FilledTonalButton）", all(
    k in s for k in (
        'Text(\n                            "反馈与建议"',
        "onClick = { openProjectIssues(context) }",
        'Text("作者主页"',
        'Text("GitHub 主页"',
        'PROJECT_GITHUB_URL = "https://github.com/qingfengOfficial/qingfeng-toolbox-app"',
        "onClick = { openAuthorPage(context) }",
        "onClick = { openGitHub(context) }",
    )
))
check("旧契约：设置迁移/恢复/选择对话框 token 完整", all(
    k in s for k in (
        "WeatherUnits.setFahrenheit",
        "WeatherUnits.setWindUnit",
        'getSharedPreferences("weather_cache", Context.MODE_PRIVATE).edit().clear()',
        'getSharedPreferences("weather_map_cache", Context.MODE_PRIVATE).edit().clear()',
        "SettingsChoiceDialog(",
        "pendingImport?.let { plan ->",
        "showResetDialog = true",
        "apiKey = \"\"",
        "SettingsTransfer.export(prefs, currentVersion)",
        "SettingsTransfer.parse(text)",
    )
))

ok = sum(1 for _, c_, _ in checks if c_)
for name, passed, detail in checks:
    print(("PASS" if passed else "FAIL"), name, (f" [{detail}]" if detail else ""))
print(f"\n{ok}/{len(checks)} passed")
raise SystemExit(0 if ok == len(checks) else 1)
