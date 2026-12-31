package com.toolbox.allinone.texttools

import com.toolbox.allinone.ui.theme.QfSurface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



private val HANZI_DEMO_CHARS = listOf("永", "龙", "我", "爱", "中", "国", "清", "风", "书", "山")
private val HANZI_SPEEDS = listOf(0.5f to "0.5×", 1f to "1×", 1.5f to "1.5×")

/**
 * R75：汉字笔顺（开源清单 #21）。
 * 内置 hanzi-writer-data 3500 常用字笔顺（Arphic Public License），Canvas 按 median 中线逐笔书写动画，
 * 支持上一笔/下一笔/重播/速度调节，非常用字自动按需在线补字并缓存。
 */
@Composable
fun HanziStrokeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val strokeRepo = remember { HanziStrokeRepository(context) }
    val dictRepo = remember { DictionaryRepository(context) }
    var input by rememberSaveable { mutableStateOf("永") }
    var data by remember { mutableStateOf<HanziStrokeData?>(null) }
    var dictInfo by remember { mutableStateOf<HanziEntry?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableIntStateOf(0) }
    var currentIdx by remember { mutableIntStateOf(-1) }
    var progress by remember { mutableFloatStateOf(0f) }
    var displayedCount by remember { mutableIntStateOf(0) }
    var manual by remember { mutableStateOf(false) }
    var playNonce by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }

    DisposableEffect(Unit) { onDispose { dictRepo.close() } }

    val target = input.trim().take(1)

    LaunchedEffect(target) {
        data = null
        dictInfo = null
        error = null
        revealed = 0
        currentIdx = -1
        progress = 0f
        displayedCount = 0
        manual = false
        if (target.isBlank()) return@LaunchedEffect
        loading = true
        val result = withContext(Dispatchers.IO) { strokeRepo.load(target) }
        result.onSuccess { data = it; error = null }
            .onFailure { error = "笔顺数据加载失败：${it.message ?: "未知错误"}"; data = null }
        loading = false
        val info = withContext(Dispatchers.IO) { runCatching { dictRepo.findHanzi(target) }.getOrNull() }
        dictInfo = info
    }

    LaunchedEffect(data, playNonce) {
        val d = data ?: return@LaunchedEffect
        if (manual) return@LaunchedEffect
        revealed = 0
        currentIdx = -1
        progress = 0f
        displayedCount = 0
        val n = d.strokes.size
        for (i in 0 until n) {
            revealed = i
            currentIdx = i
            progress = 0f
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = (620 / speed).toInt(), easing = LinearEasing),
            ) { value, _ -> progress = value }
            displayedCount = i + 1
            delay((100 / speed).toLong())
        }
        revealed = n
        currentIdx = -1
        progress = 0f
    }

    val n = data?.strokes?.size ?: 0
    val liveStroke = if (currentIdx >= 0) currentIdx + 1 else displayedCount

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "汉字笔顺",
                subtitle = "hanzi-writer-data · 3500 常用字离线 + 在线补字",
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureHero(
                title = "逐笔看汉字怎么写",
                subtitle = "接入 开源清单 #21：内置 chanind/hanzi-writer-data 3500 常用字笔顺（Arphic Public License），按中线笔迹逐笔书写演示，支持手动回看每一笔和 0.5×/1×/1.5× 速度。",
                icon = Icons.Default.Edit,
                eyebrow = "工具 · 离线数据",
            )

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MochiTextField(
                        value = input,
                        onValueChange = { input = it.take(4) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "输入一个汉字",
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("试试：", style = MaterialTheme.typography.labelMedium)
                        HANZI_DEMO_CHARS.forEach { c ->
                            MochiChip(
                                label = c,
                                selected = false,
                                onClick = { input = c },
                            )
                        }
                    }
                }
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (loading) {
                        Row(Modifier.fillMaxWidth().height(260.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(10.dp))
                            Text("正在加载笔顺数据…")
                        }
                    } else if (error != null) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
                    } else if (data != null) {
                        HanziStrokeCanvas(
                            data = data!!,
                            revealedCount = revealed,
                            currentIndex = currentIdx,
                            progress = progress,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "「${data!!.char}」共 $n 画 · 当前第 ${liveStroke.coerceIn(0, n)} 画",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (data!!.fromRemote) {
                                Text("在线补字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(onClick = {
                                if (n <= 0) return@OutlinedButton
                                manual = true
                                playNonce++
                                val next = max(0, displayedCount - 1)
                                displayedCount = next
                                if (next == 0) {
                                    revealed = 0; currentIdx = -1; progress = 0f
                                } else {
                                    revealed = next - 1; currentIdx = next - 1; progress = 1f
                                }
                            }) { Text("上一笔") }
                            FilledTonalButton(onClick = {
                                if (n <= 0) return@FilledTonalButton
                                manual = true
                                playNonce++
                                val base = if (manual && currentIdx < 0) revealed else displayedCount
                                val next = min(n, base + 1)
                                displayedCount = next
                                revealed = next - 1
                                currentIdx = next - 1
                                progress = 1f
                            }) { Text("下一笔") }
                            Button(onClick = {
                                if (n <= 0) return@Button
                                manual = false
                                playNonce++
                            }) { Text("重播") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("速度", style = MaterialTheme.typography.labelMedium)
                            HANZI_SPEEDS.forEach { (v, label) ->
                                MochiChip(
                                    label = label,
                                    selected = speed == v,
                                    onClick = { speed = v; if (!manual) playNonce++ },
                                )
                            }
                        }
                    } else {
                        Text("输入一个汉字开始演示。", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            val info = dictInfo
            if (info != null) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("字义（离线词典）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (info.pinyin.isNotBlank()) Text(info.pinyin, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        val meta = buildList {
                            if (info.radicals.isNotBlank()) add("部首 ${info.radicals}")
                            if (info.strokes.isNotBlank()) add("${info.strokes} 画")
                        }.joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (info.explanation.isNotBlank()) Text(info.explanation, style = MaterialTheme.typography.bodySmall, maxLines = 6)
                    }
                }
            }

            Text(
                "数据来源：chanind/hanzi-writer-data（Arphic Public License）；3500 常用字之外的字会从上游按需下载并缓存，离线时仅支持内置字。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HanziStrokeCanvas(
    data: HanziStrokeData,
    revealedCount: Int,
    currentIndex: Int,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val paths = remember(data) {
        data.strokes.map { svg -> runCatching { PathParser().parsePathString(svg).toPath() }.getOrElse { Path() } }
    }
    val medians = remember(data) {
        data.medians.map { pts ->
            Path().apply {
                pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
            }
        }
    }
    val currentMedian = medians.getOrNull(currentIndex)
    val currentPathMeasure = remember(currentMedian) {
        currentMedian?.let { p ->
            PathMeasure().also { it.setPath(p, false) }
        }
    }
    val segmentPath = remember { Path() }
    val bg = Color(0xFFFCF9F2)
    val ink = Color(0xFF1D2B3A)
    val accent = Color(0xFFD94F3D)
    val gridColor = Color(0xFFB9AE9F).copy(alpha = 0.5f)
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape),
    ) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            val side = min(size.width, size.height)
            val padding = side * 0.055f
            val cell = side - 2 * padding
            val ox = (size.width - cell) / 2f
            val oy = (size.height - cell) / 2f
            val thin = 1.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)

            // 米字格
            drawRect(color = gridColor, topLeft = Offset(ox, oy), size = androidx.compose.ui.geometry.Size(cell, cell), style = Stroke(width = thin * 1.2f))
            drawLine(gridColor.copy(alpha = 0.55f), Offset(ox, oy + cell / 2), Offset(ox + cell, oy + cell / 2), thin, pathEffect = dash)
            drawLine(gridColor.copy(alpha = 0.55f), Offset(ox + cell / 2, oy), Offset(ox + cell / 2, oy + cell), thin, pathEffect = dash)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(ox, oy), Offset(ox + cell, oy + cell), thin, pathEffect = dash)
            drawLine(gridColor.copy(alpha = 0.45f), Offset(ox + cell, oy), Offset(ox, oy + cell), thin, pathEffect = dash)

            val s = cell / 1024f
            withTransform({
                translate(left = ox, top = oy + 900f * s)
                scale(scaleX = s, scaleY = -s, pivot = Offset.Zero)
            }) {
                // 未书写笔画：淡墨轮廓
                for (i in paths.indices) {
                    if (i >= revealedCount && i != currentIndex) {
                        drawPath(paths[i], color = ink.copy(alpha = 0.07f))
                    }
                }
                // 已完成笔画
                for (i in 0 until revealedCount.coerceAtMost(paths.size)) {
                    drawPath(paths[i], color = ink)
                }
                // 当前笔画：沿中线生长 + 整笔淡入
                if (currentIndex in paths.indices) {
                    drawPath(paths[currentIndex], color = ink.copy(alpha = 0.10f + 0.25f * progress))
                    val pm = currentPathMeasure
                    if (pm != null && pm.length > 0f) {
                        segmentPath.reset()
                        val end = pm.length * progress.coerceIn(0f, 1f)
                        if (end > 0f) {
                            pm.getSegment(0f, end, segmentPath, true)
                            drawPath(
                                segmentPath,
                                color = accent,
                                style = Stroke(width = 78f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    } else {
                        drawPath(paths[currentIndex], color = accent.copy(alpha = progress.coerceIn(0f, 1f)))
                    }
                }
            }
        }
    }
}
