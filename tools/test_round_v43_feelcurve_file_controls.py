#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v43 静态回归：文件工具页接入 FeelCurve icon-morph / upload-progress / paper-plane-send。"""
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


feel = read("feel/FeelCurveFileTransferControls.kt")
mt = read("filetools/MtFileBrowserUi.kt")
cloud = read("filetools/cloud/CloudDriveScreen.kt")
share = read("filetools/FileShareScreen.kt")

# ── 组件文件基础质量 ──────────────────────────────────────────
check("新组件文件无 TODO / any / console.log", all(x not in feel for x in ("TODO", "console.log", ": any", " as any")))
check("组件文件包含三个导出", all(f"fun {n}(" in feel for n in ("QfIconMorphButton", "QfUploadProgressButton", "QfPaperPlaneSendButton")))
check("组件统一读取 LocalMotionEnabled", feel.count("LocalMotionEnabled.current") == 3)
check("组件使用 toggleable/clickable 与焦点环", "toggleable(" in feel and "clickable(" in feel and feel.count(".onFocusChanged {") == 3)

# ── icon-morph ───────────────────────────────────────────────
check("icon-morph 默认 45° / 320ms / 46dp 触控 / 26dp 字形", all(x in feel for x in (
    "angle: Float = 45f", "durationMs: Int = 320", "touchSize: Dp = 46.dp", "glyphSize: Dp = 26.dp",
)))
check("icon-morph 时长与角度约束", "durationMs.coerceIn(100, 1200)" in feel and "t * angle * index" in feel)
check("icon-morph 关闭动效吸附目标", "if (!motionEnabled) {\n            morph.snapTo(target)" in feel)
check("icon-morph 三线：中间淡出、上下收拢旋转 45°", all(x in feel for x in (
    "for (index in -1..1)", "val lineAlpha = if (index == 0) 1f - t else 1f",
    "val y = cy + (1f - t) * index * gap", "rotate(degrees = t * angle * index, pivot = Offset(cx, y))",
    "val lineWidth = size.width * 0.9f", "val gap = size.width * 0.28f", "StrokeCap.Round",
)))
check("icon-morph 开合强调色插值", "val lineColor = lerpColor(tint, openTint, t)" in feel and "lerpColor(" in feel)
check("icon-morph 无障碍状态与角色", all(x in feel for x in (
    'stateDescription = if (open) "已展开" else "已收起"', "role = Role.Button", "contentDescription = description",
)))

# ── upload-progress ──────────────────────────────────────────
check("upload-progress 官方默认 72dp / 5dp 弧 / 1000ms 完成停留", all(x in feel for x in (
    "diameter: Dp = 72.dp", "diameter.coerceIn(56.dp, 96.dp)", "successMs: Int = 1000",
    "settleMs = successMs.coerceIn(400, 2000)", "strokePx = 5.dp.toPx()",
))) 
check("upload-progress 圆环半径与进度弧几何", all(x in feel for x in (
    "radius = (size.minDimension - 6.dp.toPx()) / 2f", "startAngle = -90f",
    "sweepAngle = 360f * safeProgress", "color = Color(0xFF658CFF)", "StrokeCap.Round",
)))
check("upload-progress 默认蓝/成功绿/深色遮罩与天空场景", all(x in feel for x in (
    "accent: Color = Color(0xFF416EE6)", "successAccent: Color = Color(0xFF149675)",
    "Color(0xFF658CE6)", "Color(0xFFABC7FB)", "0f to Color(0xFF5F6FC4)",
    "0.55f to Color(0xFFFFA78D)", "1f to Color(0xFFFFE6A4)", "Color(0xFFFFD08A)",
    "Color(0xFF8A63B8)", "Color(0xFF473E82)", "Color(0xFF2C367A)", "Color(0x9013214D)",
)))
check("upload-progress 预览活动收拢上浮 / 完成 -4°", all(x in feel for x in (
    "rotationZ = lerp(-12f, 0f, previewShift)", "rotationZ = lerp(8f, 0f, previewShift)",
    "translationY = -liftPx * previewShift", "rotationZ = if (complete) -4f else 0f",
    "CubicBezierEasing(0.21f, 0.85f, 0.32f, 1.23f)",
)))
check("upload-progress 真实进度替代定时器", all(x in feel for x in (
    "progress: Float,", "uploading: Boolean,", "completed: Boolean,",
    "val active = uploading && !completed", "val safeProgress = progress.coerceIn(0f, 1f)",
    'text = "${(safeProgress * 100f).toInt()}%"',
)))
check("upload-progress 完成对勾缩放 1.13 与 1000ms 自动复位", all(x in feel for x in (
    "targetValue = if (complete) 1.13f else 1f", "scaleX = checkScale", "scaleY = checkScale",
    "LaunchedEffect(completed, settleMs)", "delay(settleMs.toLong())", "latestSettled()",
    "onSuccessSettled: () -> Unit = {}",
)))
check("upload-progress 可取消回调与标签", all(x in feel for x in (
    "onCancel: (() -> Unit)? = null", 'startLabel: String = "开始上传"',
    'uploadingLabel: String = "上传中"', 'completedLabel: String = "上传完成"',
    'if (onCancel != null) "取消上传" else uploadingLabel',
)))
check("upload-progress 无障碍节奏与焦点", all(x in feel for x in (
    "LiveRegionMode.Polite", 'stateDescription = if (active) "$label ${(safeProgress * 100f).toInt()}%" else label',
    "Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)",
)))

# ── paper-plane-send ─────────────────────────────────────────
check("paper-plane 官方默认 76dp 高 / 50dp 位移 / 640ms", all(x in feel for x in (
    "height: Dp = 76.dp", "travel: Dp = 50.dp", "durationMs: Int = 640",
    "height.coerceIn(56.dp, 92.dp)", "travel.coerceIn(20.dp, 80.dp)", "durationMs.coerceIn(100, 1200)",
)))
check("paper-plane 官方 7 段关键帧比例", all(x in feel for x in (
    "u < 0.18f", "u / 0.18f", "(u - 0.18f) / 0.28f", "(u - 0.46f) / 0.11f",
    "(u - 0.57f) / 0.04f", "(u - 0.61f) / 0.27f", "(u - 0.88f) / 0.12f",
)))
check("paper-plane 位移/旋转/缩放/透明度符合官方关键帧", all(x in feel for x in (
    "x = lerp(0f, -0.16f * travel, f)", "rotation = lerp(0f, -10f, f)", "scale = lerp(1f, 0.9f, f)",
    "x = lerp(-0.16f * travel, 0.65f * travel, f)", "rotation = lerp(-10f, -7f, f)",
    "x = lerp(0.65f * travel, travel, f)", "rotation = lerp(-7f, 9f, f)", "scale = lerp(1f, 0.65f, f)",
    "alpha = lerp(1f, 0f, f)", "x = lerp(travel, -0.68f * travel, f)", "scale = lerp(0.65f, 0.7f, f)",
    "x = lerp(-0.68f * travel, 0.06f * travel, f)", "scale = lerp(0.7f, 1.08f, f)",
    "scale = lerp(1.08f, 1f, f)",
)))
check("paper-plane 尾线 28° / 0.1→1 拉伸 / 0.4 处亮度峰值", all(x in feel for x in (
    "rotationZ = -28f", "scaleX = 0.1f + 0.9f * p", "transformOrigin = TransformOrigin(0f, 0.5f)",
    "p < 0.4f -> 0.95f * (p / 0.4f)", "0.95f * (1f - (p - 0.4f) / 0.6f)",
    "delayMillis = (ms * 0.18f).toInt().coerceAtLeast(0)", "durationMillis = (ms * 0.5f).toInt().coerceAtLeast(1)",
)))
check("paper-plane 官方四块路径与配色", all(x in feel for x in (
    "polygonPath(s, 2f, 23f, 53f, 4f, 37f, 50f, 23f, 35f)", "Color(0xFFF9FCFF)",
    "polygonPath(s, 2f, 23f, 53f, 4f, 19f, 30f)", "Color(0xFFDAEAFF)",
    "polygonPath(s, 19f, 30f, 53f, 4f, 24f, 35f, 20f, 45f)", "Color(0xFF8DA9ED)",
    "polygonPath(s, 20f, 45f, 24f, 35f, 29f, 40f)", "Color(0xFF4357A4)",
)))
check("paper-plane 蓝/绿渐变与发送态", all(x in feel for x in (
    "Color(0xFF659AFF)", "Color(0xFF395AE5)", "Color(0xFF3442BA)",
    "Color(0xFF1F967E)", "Color(0xFF096657)", "val done = sent && !sending",
    "val interactive = enabled && !sending",
)))
check("paper-plane 真实状态 controlling 与完成文案", all(x in feel for x in (
    "sending: Boolean = false", "sent: Boolean = false", 'sendingLabel: String = "发送中"',
    'sentTitle: String = "已发送"', 'sentSubtitle: String = "再次发送"',
    'text = "✓ $sentTitle"', 'text = if (sending) sendingLabel else label',
    "stateDescription = when {", "done -> sentTitle", "sending -> sendingLabel",
)))
check("paper-plane 飞行中防连点 / 动效关闭不飞", all(x in feel for x in (
    "var flying by remember { mutableStateOf(false) }", "if (interactive && !flying)",
    "flying = true", "taps += 1", "LaunchedEffect(taps, motionEnabled, ms)",
    "if (!motionEnabled) {\n            flying = false\n            return@LaunchedEffect",
    "graphicsLayer {\n                        val pose = paperPlanePose(flight.value, travelPx)",
)))
check("paper-plane 焦点环与禁用弱化不误伤发送态", all(x in feel for x in (
    "Modifier.border(2.dp, Color.White.copy(alpha = 0.92f), shape)",
    ".alpha(if (!enabled && !sending && !sent) 0.55f else 1f)",
    "role = Role.Button",
)))

# ── 文件浏览器顶栏接入 ───────────────────────────────────────
check("MtBrowserTopBar 引入 QfIconMorphButton", "import com.toolbox.allinone.feel.QfIconMorphButton" in mt)
check("顶栏菜单改为开合变形键", all(x in mt for x in (
    "QfIconMorphButton(\n                open = selectionMode,",
    "onToggle = { if (selectionMode) onExitSelection() else onMenu() },",
    "modifier = Modifier.size(46.dp)", "tint = p.onTopBar", "openTint = p.accent",
    'description = if (selectionMode) "退出选择" else "本地存储与文件夹"',
)))
check("顶栏旧 Menu/Close 图标与导入已移除", all(x not in mt for x in (
    "if (selectionMode) Icons.Default.Close else Icons.Default.Menu",
    "import androidx.compose.material.icons.filled.Close", "import androidx.compose.material.icons.filled.Menu",
    "IconButton(onClick = if (selectionMode) onExitSelection else onMenu",
)))
check("顶栏仍由两处 MtBrowserTopBar 共用", mt.count("MtBrowserTopBar(") == 2)

# ── 云枢网盘接入 ─────────────────────────────────────────────
check("CloudDriveScreen 引入 QfUploadProgressButton 并移除旧上传图标", "import com.toolbox.allinone.feel.QfUploadProgressButton" in cloud and "import androidx.compose.material.icons.filled.CloudUpload" not in cloud)
check("上传状态覆盖标题/副标题/进度/活动/完成", all(x in cloud for x in (
    'var uploadCardActive by remember { mutableStateOf(false) }',
    'var uploadCardCompleted by remember { mutableStateOf(false) }',
    'var uploadCardProgress by remember { mutableFloatStateOf(0f) }',
    'var uploadCardTitle by remember { mutableStateOf("上传文件") }',
    'var uploadCardSubtitle by remember { mutableStateOf("选择本地文件上传到云枢个人空间") }',
)))
check("上传回调同步真实字节进度到圆环", all(x in cloud for x in (
    "val fileFraction = if (total <= 0L) 1f else",
    "transferProgress = fileFraction",
    "uploadCardProgress = ((index + fileFraction) / uris.size).coerceIn(0f, 1f)",
    'uploadCardSubtitle = if (total <= 0L) "正在上传…" else "${formatBytes(sent)} / ${formatBytes(total)}"',
    "repository.uploadUri(uri, currentFolderId) { sent, total ->",
)))
check("上传完成才置完成态，失败复位", all(x in cloud for x in (
    "var succeeded = false", "uploadCardProgress = 1f",
    'uploadCardSubtitle = "已同步到云枢个人空间"', "succeeded = true", "refresh()",
    "uploadCardCompleted = succeeded", "if (!succeeded) {", 'uploadCardTitle = "上传文件"',
)))
check("上传入口卡片接入全部参数与 56dp 紧凑圆环", all(x in cloud for x in (
    "QfUploadProgressButton(", "title = uploadCardTitle", "subtitle = uploadCardSubtitle",
    "progress = uploadCardProgress", "uploading = uploadCardActive", "completed = uploadCardCompleted",
    'onClick = { uploadLauncher.launch(arrayOf("*/*")) }',
    "enabled = role != \"viewer\" && !uploadCardActive", "diameter = 56.dp", "onSuccessSettled = {",
    "if (!uploadCardActive) {", "uploadCardCompleted = false",
)))
check("上传完成后 1s 由组件回调复位到空闲文案", all(x in cloud for x in (
    "uploadCardProgress = 0f", 'uploadCardTitle = "上传文件"',
    'uploadCardSubtitle = "选择本地文件上传到云枢个人空间"',
)))
check("云枢旧能力保留：分片续传、下载、新建文件夹、波浪进度", all(x in cloud for x in (
    "repository.uploadUri(", "downloadToDownloads(", "QfWavyProgress(", "新建文件夹",
    "OutlinedButton(onClick = { dialog = \"create\" }, modifier = Modifier.fillMaxWidth()",
)))
check("云枢保留可访问性文案与登录按钮", '"上传文件"' in cloud and "Button(onClick = { connect() }" in cloud)

# ── 文件快传接入 ─────────────────────────────────────────────
check("FileShareScreen 引入 QfPaperPlaneSendButton", "import com.toolbox.allinone.feel.QfPaperPlaneSendButton" in share)
check("快传维护 sendSucceeded 状态", 'var sendSucceeded by remember { mutableStateOf(false) }' in share)
check("加入文件/扫描文件夹/再发送/开始发送时清空成功态", share.count("sendSucceeded = false") >= 4)
check("全部发送成功才置发送完成态", 'files = emptyList()\n                    folderSpecs = emptyList()\n                    sendSucceeded = true' in share)
check("发送主按钮替换为纸飞机键且目标/条件/取消逻辑保留", all(x in share for x in (
    "QfPaperPlaneSendButton(",
    'label = "发送 ${files.size + folderSpecs.size} 个文件"',
    "onClick = { val targets = peers.filter { p -> \"${p.address}:${p.port}\" in selectedPeerKeys }; targets.firstOrNull()?.let { startSend(it, destinations = targets) } }",
    "enabled = transferJob == null && selectedPeerKeys.isNotEmpty() && (files.isNotEmpty() || folderSpecs.isNotEmpty())",
    "sending = transferJob != null", "sent = sendSucceeded",
    "OutlinedButton(", 'Text("取消发送")',
)))
check("快传旧发送按钮块已移除", "Icon(Icons.Default.Send, null)" not in share and 'Text("发送 ${files.size + folderSpecs.size} 个文件")' not in share)
check("快传仍保留进度/历史/取消任务合同", all(x in share for x in (
    "QfWavyProgress(", "transferJob?.cancel()", "status = \"已取消发送\"",
    "service.sendFilesToPeers(destinations, allSpecs)", "history = (results.reversed() + history).take(MAX_SHARE_HISTORY)",
)))

print(f"{passed}/{passed} Round v43 static assertions passed")
