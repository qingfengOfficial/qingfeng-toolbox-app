from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
FEEL = SRC / "feel"
MEDIA = SRC / "media"
UPDATE = SRC / "update"

toast = (FEEL / "FeelCurveToastExit.kt").read_text(encoding="utf-8")
period = (FEEL / "FeelCurvePeriodBars.kt").read_text(encoding="utf-8")
modal = (FEEL / "FeelCurveModalEntrance.kt").read_text(encoding="utf-8")
player = (MEDIA / "MediaPlayerScreen.kt").read_text(encoding="utf-8")
report = (MEDIA / "MusicReportScreen.kt").read_text(encoding="utf-8")
auto = (UPDATE / "AutoUpdateDialog.kt").read_text(encoding="utf-8")
software = (UPDATE / "SoftwareUpdateDialog.kt").read_text(encoding="utf-8")

auto_dialog = auto[auto.index("fun UpdateAvailableDialog("):auto.index("@Composable\nprivate fun UpdateDownloadPanel")]
auto_close = auto_dialog[auto_dialog.index("val closeDialog: () -> Unit"):auto_dialog.index("Dialog(\n        onDismissRequest = closeDialog")]
software_dialog = software[software.index("fun SoftwareUpdateDialog("):software.index("showUpdateDialog?.let { info ->")]


def balanced(text: str) -> bool:
    balance = 0
    parens = 0
    i = 0
    n = len(text)
    in_string = False
    in_line = False
    in_block = False
    raw = False
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if in_line:
            if c == "\n":
                in_line = False
        elif in_block:
            if c == "*" and nxt == "/":
                in_block = False
                i += 1
        elif raw:
            if text[i:i + 3] == '"""':
                raw = False
                i += 2
        elif in_string:
            if c == "\\":
                i += 1
            elif c == '"':
                in_string = False
        else:
            if c == "/" and nxt == "/":
                in_line = True
                i += 1
            elif c == "/" and nxt == "*":
                in_block = True
                i += 1
            elif text[i:i + 3] == '"""':
                raw = True
                i += 2
            elif c == '"':
                in_string = True
            elif c == "{":
                balance += 1
            elif c == "}":
                balance -= 1
            elif c == "(":
                parens += 1
            elif c == ")":
                parens -= 1
        i += 1
    return balance == 0 and parens == 0 and not in_string and not in_block and not raw


checks = {
    # ===== toast-exit =====
    "toast: 官方参数 enter 220 / exit 190 / travel 16dp / hold 2600 保留": all(x in toast for x in [
        "const val EnterMs: Int = 220",
        "const val ExitMs: Int = 190",
        "val Travel: Dp = 16.dp",
        "const val HoldMs: Int = 2600",
    ]),
    "toast: 官方入场 cubic-bezier(.16,1,.3,1)": "CubicBezierEasing(0.16f, 1f, 0.3f, 1f)" in toast,
    "toast: 官方退场 cubic-bezier(.4,0,1,1)": "CubicBezierEasing(0.4f, 0f, 1f, 1f)" in toast,
    "toast: 进度 -1→0→+1 对应左入右出": all(x in toast for x in [
        "Animatable(if (visible) -1f else 1f)",
        "targetValue = 0f",
        "targetValue = 1f",
    ]),
    "toast: 只改绘制层平移与透明度": all(x in toast for x in [
        "translationX = p * travelPx",
        "alpha = (1f - abs(p)).coerceIn(0f, 1f)",
        ".graphicsLayer {",
    ]),
    "toast: 中途显示从当前进度接回且退出完成回调最新值": all(x in toast for x in [
        "rememberUpdatedState(onExitFinished)",
        "latestExitFinished()",
    ]) and "LaunchedEffect(visible, feel.enabled, feel.scale, enterMs, exitMs)" in toast,
    "toast: 减少动效直接落位并立即完成退场": "if (!feel.enabled)" in toast and "progress.snapTo(if (visible) 0f else 1f)" in toast,
    "toast: 退场清语义且不重复计时": "modifier.clearAndSetSemantics { }" in toast and "delay(" not in toast and "kotlinx.coroutines.delay" not in toast,
    "toast: 不搬官方演示固定右下角/槽位布局": all(x not in toast for x in ["280", "52.dp", "bottom-end", "Alignment.BottomEnd"]),
    "toast: 组件带 content lambda 与 onExitFinished": "content: @Composable () -> Unit" in toast and "onExitFinished: () -> Unit" in toast,
    "player: 导入 QfToastExit": "import com.toolbox.allinone.feel.QfToastExit" in player,
    "player: 两处轻提示改为 PlayerToastSlot": player.count("PlayerToastSlot(") == 3 and player.count("message = ") >= 2,
    "player: 宿主保留最后一条文案直到退场完成": all(x in player for x in [
        "private data class PlayerToastMessage",
        "var lastMessage by remember { mutableStateOf<PlayerToastMessage?>(null) }",
        "LaunchedEffect(message) {",
        "val shown = message ?: lastMessage ?: return",
        "onExitFinished = { if (message == null) lastMessage = null }",
        "PlayerToast(shown.text, shown.error, ink, voyage)",
    ]),
    "player: 轻提示带 polite liveRegion": "liveRegion = LiveRegionMode.Polite" in player and "import androidx.compose.ui.semantics.liveRegion" in player,
    "player: 原 PlayerToast 外观保持不变": all(x in player for x in [
        "private fun PlayerToast(text: String, error: Boolean, ink: Color, voyage: Boolean)",
        "RoundedCornerShape(50)",
        "MaterialTheme.colorScheme.error.copy(alpha = 0.20f)",
        "maxLines = 2",
    ]),
    "player: 错误与下载提示不再直接调用旧 PlayerToast": player.count("PlayerToastSlot(") == 3 and "state.errorMessage?.let { err -> PlayerToast(" not in player and "downloadMessage?.let { msg ->" not in player,

    # ===== period-bars =====
    "bars: 官方参数 height 60 / duration 320 / 柱宽 59%": all(x in period for x in [
        "val Height: Dp = 60.dp",
        "const val DurationMs: Int = 320",
        "const val BarWidthFraction: Float = 0.59f",
    ]),
    "bars: 官方曲线 cubic-bezier(.22,.74,.22,1)": "CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)" in period,
    "bars: 柱形 6dp 顶圆角 / 2dp 底圆角": all(x in period for x in [
        "topStart = 6.dp",
        "topEnd = 6.dp",
        "bottomStart = 2.dp",
        "bottomEnd = 2.dp",
    ]),
    "bars: 3 条等分网格线 + 底线": "private const val PeriodGridLines = 3" in period and "for (i in 0..PeriodGridLines)" in period and "drawLine(" in period,
    "bars: 默认高亮峰值、点击切换/再点取消": all(x in period for x in [
        "val peakIndex = bars.indices.maxByOrNull { bars[it].value } ?: 0",
        "val activeIndex = selectedIndex?.takeIf { it in bars.indices } ?: peakIndex",
        "selectedIndex = if (selectedIndex == index) null else index",
    ]),
    "bars: 高度 320ms Animatable 过渡、减少动效直落": all(x in period for x in [
        "val fraction = remember { Animatable(0f) }",
        "animationSpec = tween(feel.ms(durationMs), easing = PeriodBarsEase)",
        "if (!feel.enabled)",
        "fraction.snapTo(targetFraction)",
    ]),
    "bars: 选中柱渐变+主色光晕、未选中中性色": all(x in period for x in [
        "val highlightTop = lerp(accent, Color.White, 0.58f)",
        "Brush.verticalGradient(listOf(highlightTop, accent))",
        "SolidColor(barColor)",
        "ambientColor = accent.copy(alpha = 0.38f)",
        "spotColor = accent.copy(alpha = 0.38f)",
    ]),
    "bars: 不写死官方橙色，主题中性色由外部传入": all(x not in period for x in ["0xFFFFE2A0", "0xFFFF8729", "ff8729", "ffe2a0", "kWh"]),
    "bars: 柱顶短数值 + 底部刻度 + 选中说明行": all(x in period for x in [
        "bar.valueLabel",
        "bar.label",
        "activeBar.detailLabel",
        "unit",
    ]),
    "bars: 交互语义 Role.Button / selected / contentDescription": all(x in period for x in [
        "role = Role.Button",
        "selected = active",
        "contentDescription = readout",
        "onClickLabel = if (active)",
    ]),
    "bars: 6/7/12 柱紧凑字号适配": "val compact = bars.size >= 8" in period and "if (compact) 7.sp else 8.sp" in period and "if (compact) 7.sp else 9.sp" in period,
    "bars: 空列表安全返回且 selected 随周期标签重置": "if (bars.isEmpty()) return" in period and "var selectedIndex by remember(labelsKey)" in period,
    "report: 导入 QfPeriodBar / QfPeriodBars": "import com.toolbox.allinone.feel.QfPeriodBar" in report and "import com.toolbox.allinone.feel.QfPeriodBars" in report,
    "report: 柱值映射为分钟数+真实时长/次数详情": all(x in report for x in [
        "val bars = buckets.map { bucket ->",
        "kotlin.math.ceil(bucket.durationMs / 60000.0)",
        "detailLabel = \"${MusicReportBuilder.formatDuration(bucket.durationMs)} · ${bucket.plays} 次\"",
    ]),
    "report: 周期柱图接入音乐主题色与官方中性色": all(x in report for x in [
        "QfPeriodBars(",
        "accent = accent",
        "inactiveColor = if (dark) Color(0xFF635E64) else Color(0xFFDCDFE8)",
        "mutedColor = muted",
        "unit = \"分钟\"",
    ]),
    "report: 移除旧 112dp/76f 手写柱图但保留三个分布调用": all(x not in report for x in ["height(112.dp)", "76f * (bucket.ratio / maxRatio)"]) and all(x in report for x in [
        "ReportBarChart(report.hourBuckets, dark, accent, muted)",
        "ReportBarChart(report.weekdayBuckets, dark, accent, muted)",
        "ReportBarChart(report.monthBuckets, dark, accent, muted)",
    ]),

    # ===== modal-entrance =====
    "modal: 官方参数 180/220/150/offset 8dp/scale 0.98/scrim rgba(7,8,10,.62)": all(x in modal for x in [
        "const val OverlayMs: Int = 180",
        "const val PanelMs: Int = 220",
        "const val CloseMs: Int = 150",
        "val Offset: Dp = 8.dp",
        "const val Scale: Float = 0.98f",
        "Color(0x9E07080A)",
    ]),
    "modal: 官方面板曲线 cubic-bezier(.2,.8,.2,1) 与遮罩 linear": "CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)" in modal and "easing = LinearEasing" in modal,
    "modal: 遮罩与面板并行、关闭 150ms 后回调": all(x in modal for x in [
        "launch {",
        "overlayProgress.animateTo(",
        "panelProgress.animateTo(",
        "latestOnCloseComplete()",
    ]),
    "modal: 面板 opacity / translateY / scale 仅走 graphicsLayer": all(x in modal for x in [
        ".graphicsLayer {",
        "alpha = p",
        "translationY = (1f - p) * offsetPx",
        "scaleX = s",
        "scaleY = s",
        "val s = scale + (1f - scale) * p",
    ]),
    "modal: 减少动效直接落位并完成关闭": "overlayProgress.snapTo(target)" in modal and "panelProgress.snapTo(target)" in modal and "if (!open) latestOnCloseComplete()" in modal,
    "modal: 可自绘遮罩/可关闭遮罩、支持点击遮罩回调": all(x in modal for x in [
        "showScrim: Boolean = true",
        "onScrimClick: (() -> Unit)? = null",
        "indication = null",
        "onClick = onScrimClick",
    ]),
    "modal: 首帧请求焦点并保留 focusable 容器": all(x in modal for x in [
        "val focusRequester = remember { FocusRequester() }",
        "focusRequester.requestFocus()",
        ".focusRequester(focusRequester)",
        ".focusable()",
        "requestInitialFocus: Boolean = true",
    ]),
    "modal: 不新增依赖、无 TODO/FIXME": "TODO" not in modal and "FIXME" not in modal,
    "auto-update: 导入 QfModalEntrance 并保留防误触 DialogProperties": "import com.toolbox.allinone.feel.QfModalEntrance" in auto and all(x in auto_dialog for x in [
            "dismissOnClickOutside = false",
            "dismissOnBackPress = false",
            "usePlatformDefaultWidth = false",
        ]),
    "auto-update: closeDialog 先暂停再进入 closing 而不立即 onDismiss": all(x in auto_close for x in [
        "if (!closing)",
        "controller.pause()",
        "closing = true",
    ]) and "onDismiss()" not in auto_close,
    "auto-update: 回调与新 Dialog 关闭入口保持": all(x in auto_dialog for x in [
        "onDismissRequest = closeDialog",
        "IconButton(onClick = closeDialog",
        "closeDialog = closeDialog",
    ]),
    "auto-update: Surface 包裹 QfModalEntrance 且不叠第二层遮罩": all(x in auto_dialog for x in [
        "QfModalEntrance(",
        "open = !closing",
        "onCloseComplete = onDismiss",
        "showScrim = false",
    ]) and auto_dialog.count("QfModalEntrance(") == 1,
    "software-update: 导入 QfModalEntrance 并改 Dialog 返回键走退场": all(x in software for x in [
        "import com.toolbox.allinone.feel.QfModalEntrance",
        "var closing by remember { mutableStateOf(false) }",
        "onDismissRequest = { if (!closing) closing = true }",
    ]),
    "software-update: 顶部与底部关闭按钮均先置 closing": all(x in software for x in [
        "IconButton(onClick = { closing = true }, modifier = Modifier.size(44.dp))",
        "OutlinedButton(onClick = { closing = true }, modifier = Modifier.fillMaxWidth())",
    ]) and "onClick = onDismiss" not in software,
    "software-update: Surface 包裹 QfModalEntrance 并保留外部点击不关闭": all(x in software_dialog for x in [
        "QfModalEntrance(",
        "open = !closing",
        "onCloseComplete = onDismiss",
        "showScrim = false",
        "dismissOnClickOutside = false",
    ]) and software_dialog.count("QfModalEntrance(") == 1,
    "software-update: 未回退成 usePlatformDefaultWidth = false 的旧写法": "DialogProperties(usePlatformDefaultWidth = false)" not in software,

    # ===== files =====
    "files: 新增三个 FeelCurve 组件文件存在且包名正确": all(
        text.startswith("package com.toolbox.allinone.feel")
        for text in (toast, period, modal)
    ),
    "files: 全部改动 Kotlin 文件括号/圆括号平衡": all(
        balanced(text)
        for text in (toast, period, modal, player, report, auto, software)
    ),
}

print("v65 FeelCurve toast-exit / period-bars / modal-entrance static checks:")
for label, ok in checks.items():
    print(("PASS  " if ok else "FAIL  ") + label)
passed = sum(checks.values())
print(f"v65 static checks: {passed}/{len(checks)}")
raise SystemExit(0 if passed == len(checks) else 1)
