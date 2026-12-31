#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38u 静态回归：7 个交互技能驱动的动效/手势打磨（不跑 Gradle）。

覆盖：长按进度线性与生命周期、刻度旋钮直接跟手、阅读翻页动量投影与可抓回、
悬浮球拖拽去重组与 44dp 热区、QfSurface 按压遮罩绘制阶段读取、导航指示器
Animatable + graphicsLayer + reduced-motion、手感实验室示例同步。
"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

passed = 0


def check(name: str, cond: bool) -> None:
    global passed
    assert cond, name
    passed += 1
    print(f"PASS  {name}")


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


feel_spec = read("feel/FeelSpec.kt")
hold = read("feel/HoldToConfirm.kt")
dial = read("feel/FeelDial.kt")
lab = read("feel/FeelLabControls.kt")
geometry = read("reader/ReaderPageTurnGeometry.kt")
surface = read("reader/ReaderPageTurnSurface.kt")
music_ball = read("media/MusicFloatingBall.kt")
radio_ball = read("media/RadioFloatingBall.kt")
design = read("ui/theme/QfDesignSystem.kt")
feature_nav = read("ui/FeatureLiquidGlassCapsuleNav.kt")
module_nav = read("ui/ModuleCapsuleNavBar.kt")
music_nav = read("media/MusicStyledNavBar.kt")

# --- FeelSpec：线性长按、强 ease-out、动量投影 ---
check(
    "FeelSpec 长按进度改为线性曲线",
    "val holdEase: Easing = LinearEasing" in feel_spec and "CubicBezierEasing(0.45f, 0f, 0.6f, 1f)" not in feel_spec,
)
check(
    "FeelSpec 新增强 ease-out、160ms 回位与 0.998 投影",
    "val strongEaseOut: Easing" in feel_spec
    and "const val HOLD_RELEASE_MS = 160" in feel_spec
    and "const val DECELERATION_RATE = 0.998f" in feel_spec
    and "fun project(velocityPxPerSec: Float" in feel_spec
    and "decelerationRate / (1f - decelerationRate)" in feel_spec,
)

# --- HoldToConfirm ---
check(
    "长按确认按真实 holdMs 线性推进",
    "easing = LinearEasing" in hold
    and "durationMillis = holdMs.coerceAtLeast(1)" in hold
    and "HOLD_RELEASE_MS" in hold
    and "strongEaseOut" in hold,
)
check(
    "长按填充条只动 graphicsLayer.scaleX 不触发布局",
    "scaleX = progress.value.coerceIn(0f, 1f)" in hold
    and "TransformOrigin(0f, 0.5f)" in hold
    and "fillMaxWidth(progress.value" not in hold
    and "fillMaxHeight()" not in hold,
)
check(
    "长按文字颜色阈值用 derivedStateOf 避免逐帧重组",
    "derivedStateOf { progress.value > 0.45f }" in hold and "if (filledInk)" in hold,
)
check(
    "长按计时协程挂在 pointerInput coroutineScope 内",
    "coroutineScope" in hold
    and "val fillJob = launch" in hold
    and "tryAwaitRelease()" in hold
    and "fillJob.cancel()" in hold
    and "rememberCoroutineScope" not in hold
    and "LaunchedEffect(enabled)" in hold,
)
check(
    "长按确认补无障碍 Button/长按语义与 48dp 高度",
    "clearAndSetSemantics" in hold
    and "Role.Button" in hold
    and "onLongClick(label = \"长按确认\")" in hold
    and "heightIn(min = 48.dp)" in hold,
)

# --- FeelDial ---
check(
    "FeelDial 拖动阶段直接写 float 状态 1:1 跟手",
    "mutableFloatStateOf" in dial
    and "dragAngle.floatValue = detent + (clamped - detent) * follow" in dial
    and "val presentedAngle = if (dragging.value) dragAngle.floatValue else turn.value" in dial
    and dial.count("scope.launch") == 1,
)
check(
    "FeelDial 松手对齐呈现角度后弹簧吸附",
    "turn.snapTo(dragAngle.floatValue)" in dial
    and "turn.animateTo(target, feel.spring())" in dial
    and "pointerInput(range, feel.enabled, feel.scale, sizePx)" in dial,
)
check(
    "FeelDial 暴露可调节语义",
    "setProgress" in dial
    and "stateDescription" in dial
    and "progressBarRangeInfo = ProgressBarRangeInfo(" in dial,
)

# --- 翻页几何：距离 OR 速度/动量投影 ---
check(
    "翻页几何新增速度参数与动量投影函数",
    "const val COMMIT_THRESHOLD_RATIO = 0.22f" in geometry
    and "const val PROJECTED_COMMIT_RATIO = 0.5f" in geometry
    and "const val MIN_FLING_WIDTHS_PER_SEC = 0.35f" in geometry
    and "fun project(velocityPxPerSec: Float" in geometry
    and "velocityPxPerSec: Float = 0f" in geometry
    and "val projected = dragPx + project(velocityPxPerSec)" in geometry,
)


def mirror_should_commit(drag: float, width: float, thr: float = 0.22, velocity: float = 0.0) -> bool:
    if width <= 0:
        return False
    if abs(drag) >= width * thr:
        return True
    if velocity == 0 or drag == 0:
        return False
    if (drag > 0) != (velocity > 0):
        return False
    if abs(velocity) < width * 0.35:
        return False
    projected = drag + (velocity / 1000.0) * 0.998 / (1.0 - 0.998)
    return abs(projected) >= width * 0.5


check(
    "翻页距离阈值 / 轻扫 / 反向甩回 / 慢拖 判定符合技能规则",
    mirror_should_commit(-220, 1000)
    and not mirror_should_commit(-219, 1000)
    and mirror_should_commit(-80, 1000, velocity=-900)
    and not mirror_should_commit(-100, 1000, velocity=-100)
    and not mirror_should_commit(-150, 1000, velocity=1200)
    and mirror_should_commit(-260, 1000, velocity=1200)
    and not mirror_should_commit(-80, 1080, velocity=-900),
)

# --- ReaderPageTurnSurface ---
check(
    "阅读翻页 TRACK 直接 float 状态、RELEASE 弹簧继承松手速度",
    "var liveOffset by remember { mutableFloatStateOf(0f) }" in surface
    and "val settleOffset = remember { Animatable(0f) }" in surface
    and "initialVelocity = releaseVelocity" in surface
    and "QfMochiMotion.spec(" in surface
    and "QfSpringToken.Control" in surface
    and "QfSpringToken.Settle" in surface
    and "FastOutSlowInEasing" not in surface
    and "dragOffset" not in surface
    and surface.count("scope.launch") == 1,
)
check(
    "阅读翻页边界橡皮筋 + 松手速度判定 + 可中途抓回",
    "FeelSpec.rubberBand(raw, 0f, 0f, edgeResistPx)" in surface
    and "velocityPxPerSec = dragVelocity" in surface
    and "settleJobHolder[0]?.cancel()" in surface
    and "val presented = if (settling) settleOffset.value else liveOffset" in surface
    and "val offsetNow: () -> Float = { if (dragging) liveOffset else settleOffset.value }" in surface
    and "delay(120)" in surface
    and "finally" in surface,
)
check(
    "阅读点击翻页从当前进度重定向且尊重关闭动效",
    "if (!motionEnabled)" in surface
    and "if (progress.value >= 0.999f) progress.snapTo(0f)" in surface
    and "progress.animateTo(" in surface
    and "easing = FeelSpec.strongEaseOut" in surface,
)
check(
    "ReaderPageTurnGeometryTest 覆盖投影与速度判定",
    "exponential projection matches 0_998 deceleration" in (
        ROOT / "app/src/test/java/com/toolbox/allinone/reader/ReaderPageTurnGeometryTest.kt"
    ).read_text(encoding="utf-8")
    and "short flick commits when projected landing passes half width" in (
        ROOT / "app/src/test/java/com/toolbox/allinone/reader/ReaderPageTurnGeometryTest.kt"
    ).read_text(encoding="utf-8"),
)

# --- 悬浮球 ---
check(
    "音乐悬浮球拖动只在布局阶段读取位置，不重组整球",
    "val positionModifier = if (expanded) {\n        // 在布局阶段的 offset lambda 内读取并 clamp" in music_ball
    and "dragX.coerceIn(-panelMaxLeft, 0f).roundToInt()" in music_ball
    and "dragX.coerceIn(-maxLeft, 0f).roundToInt()" in music_ball
    and "val x = dragX.coerceIn" not in music_ball
    and "LaunchedEffect(configuration.screenWidthDp, configuration.screenHeightDp, expanded)" in music_ball,
)
check(
    "音乐悬浮球面板按钮提升到 44dp 热区",
    music_ball.count("Modifier.size(44.dp)") == 5
    and "Modifier.size(32.dp)" not in music_ball
    and "Modifier.size(38.dp)" not in music_ball,
)
check(
    "电台悬浮球沿用拖动位置并提升到 44dp 热区",
    "dragX.coerceIn(-panelMaxLeft, 0f).roundToInt()" in radio_ball
    and "dragX.coerceIn(-maxLeft, 0f).roundToInt()" in radio_ball
    and radio_ball.count("Modifier.size(44.dp)") == 4
    and "Modifier.size(32.dp)" not in radio_ball
    and "Modifier.size(38.dp)" not in radio_ball,
)
check(
    "两个悬浮球保留既有边界契约与测试依赖字符串",
    all(token in radio_ball for token in [
        "clampFloatingBallDrag(", "change.consume()",
        "rememberSaveable { mutableFloatStateOf(0f) }",
        "screenWidthDp.dp - 82.dp", "screenHeightDp.dp - 230.dp", "96.dp.toPx()",
        "LocalMotionEnabled.current", "RADIO_FLOATING_BALL_EXPAND",
    ])
    and all(token in music_ball for token in [
        "clampFloatingBallDrag(", "screenWidthDp.dp - 82.dp",
        "screenHeightDp.dp - 230.dp", "96.dp.toPx()",
    ]),
)

# --- QfSurface ---
check(
    "QfSurface 按压遮罩改在绘制阶段读取 pressOverlay",
    "Modifier.drawBehind" in design
    and "if (pressOverlay > 0.01f) {" in design
    and "drawRect(color = pressColor.copy(alpha = 0.055f * pressOverlay))" in design
    and "if (onClick != null && pressOverlay > 0.01f)" not in design,
)

# --- 导航指示器 ---
for label, src in [
    ("特性页液态玻璃", feature_nav),
    ("模块胶囊", module_nav),
    ("音乐底栏", music_nav),
]:
    check(
        f"{label}导航指示器 Animatable + graphicsLayer 并受动效开关控制",
        "Animatable" in src
        and "LaunchedEffect(" in src
        and "graphicsLayer" in src
        and "LocalMotionEnabled.current" in src
        and "LocalMotionScale.current" in src
        and "QfMochiMotion.spec(" in src
        and "import androidx.compose.animation.core.animateDpAsState" not in src
        and "import androidx.compose.animation.core.spring" not in src
        and "animateDpAsState(" not in src,
    )
check(
    "特性页/音乐底栏滑动切页改为松手位移或轻扫速度判定",
    all(t in feature_nav for t in [
        "distanceThreshold = 44.dp.toPx()", "flingThreshold = 420.dp.toPx()",
        "val direction = if (fling) velocity else totalDrag",
    ])
    and all(t in music_nav for t in [
        "distanceThreshold = 44.dp.toPx()", "flingThreshold = 420.dp.toPx()",
        "val direction = if (fling) velocity else totalDrag",
    ]),
)

# --- 手感实验室：12 控件仍在，新交互模式同步 ---
check(
    "手感实验室 12 控件示例名保持完整",
    all(f"fun {name}(" in lab for name in [
        "HoldToConfirmDemo", "SwipeToConfirmDemo", "SnapGridDemo", "PullRefreshDemo",
        "DetentDialDemo", "OdometerDemo", "NotchSliderDemo", "PebbleRatingDemo",
        "LikeBurstDemo", "CopyMorphDemo", "BellToggleDemo", "CodeShakeDemo",
    ]),
)
check(
    "手感实验室长按/旋钮/滑块/网格/下拉/滑动确认同步直接跟手",
    "coroutineScope" in lab
    and "showTremble" in lab
    and "dragAngle.floatValue = detent + (clamped - detent) * follow" in lab
    and "dragPos.floatValue = next" in lab
    and "dragX.floatValue = dragAccumulated" in lab
    and "displayedX()" in lab
    and "scope.launch {\n                            pos.snapTo" not in lab
    and "scope.launch {\n                            x.snapTo" not in lab
    and "pullHint" in lab,
)

# --- 全局：不从 scale(0) 入场 ---
scale_zero = []
for kt in APP.rglob("*.kt"):
    text = kt.read_text(encoding="utf-8")
    if re.search(r"initialScale\s*=\s*0f|startingScale\s*=\s*0f", text):
        scale_zero.append(str(kt.relative_to(APP)))
check("全仓无 scale(0) 入场", not scale_zero)

print(f"{passed}/{passed} Round v38u motion/gesture polish assertions passed.")
