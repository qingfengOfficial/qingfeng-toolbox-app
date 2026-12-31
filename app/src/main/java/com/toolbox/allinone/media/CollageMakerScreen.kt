package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfSurface
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.collages.components.Collage
import com.t8rin.collages.components.CollageTypeSelection
import com.t8rin.collages.image.ImageDecoder
import com.t8rin.collages.model.CollageType
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiChip


private data class CollageAspect(val label: String, val ratio: Float)
private data class CollageBg(val name: String, val color: Color)
private data class PendingCollageSave(val name: String, val bitmap: Bitmap, val width: Int, val height: Int)

private val COLLAGE_ASPECTS = listOf(
    CollageAspect("1:1", 1f),
    CollageAspect("4:5", 4f / 5f),
    CollageAspect("3:4", 3f / 4f),
    CollageAspect("16:9", 16f / 9f),
    CollageAspect("9:16", 9f / 16f),
)

private val COLLAGE_BACKGROUNDS = listOf(
    CollageBg("纯白", Color.White),
    CollageBg("奶油", Color(0xFFF6EFE6)),
    CollageBg("雾灰", Color(0xFFE8ECF2)),
    CollageBg("墨黑", Color(0xFF111318)),
    CollageBg("鼠尾草", Color(0xFFDDE7DD)),
)

/**
 * R74：模板拼图。
 *
 * 拼图布局目录（5000+ 模板）、手势拖拽/缩放/旋转、相框圆角与导出渲染直接移植自
 * T8RIN/ImageToolbox 的 lib/collages（Apache-2.0，包名保持 com.t8rin.collages）。
 * 适配层只替换 coil3 图片解码为 Android BitmapFactory + LruCache，兼容工程 Coil 2。
 */
@Composable
fun CollageMakerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var collageType by remember { mutableStateOf(CollageType.Empty) }
    var layoutCount by remember { mutableIntStateOf(0) }
    var aspectIndex by rememberSaveable { mutableIntStateOf(0) }
    var bgIndex by rememberSaveable { mutableIntStateOf(0) }
    var spacing by rememberSaveable { mutableFloatStateOf(8f) }
    var corner by rememberSaveable { mutableFloatStateOf(14f) }
    var exportRequested by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var outputSize by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("先选择 2–9 张图片，再从模板列表里挑一个拼图布局；预览里可单指拖动、双指缩放/旋转。") }
    var statusIsError by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf("") }
    var pendingSave by remember { mutableStateOf<PendingCollageSave?>(null) }
    var revision by remember { mutableIntStateOf(0) }

    fun updateStatus(message: String, error: Boolean = false) {
        status = message
        statusIsError = error
    }

    val saver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val pending = pendingSave
        pendingSave = null
        exporting = false
        if (pending == null) return@rememberLauncherForActivityResult
        if (uri == null) {
            if (!pending.bitmap.isRecycled) pending.bitmap.recycle()
            updateStatus("已取消保存")
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        if (!pending.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) error("PNG 编码失败")
                    } ?: error("无法打开输出文件")
                }
            }
            if (!pending.bitmap.isRecycled) pending.bitmap.recycle()
            result.onSuccess {
                savedMessage = "已保存：${pending.name}（${pending.width}×${pending.height}）"
                updateStatus("拼图已导出，可在相册或文件管理器中查看")
            }.onFailure {
                updateStatus("保存失败：${it.message ?: "未知错误"}", true)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        if (uris.size > 9) updateStatus("单次最多 9 张，已保留前 9 张", true)
        val limited = uris.take(9)
        ImageDecoder.clearCache()
        collageType = CollageType.Empty
        layoutCount = 0
        revision += 1
        savedMessage = ""
        imageUris = limited
        updateStatus("已选择 ${limited.size} 张图片，正在加载该张数的拼图模板…")
    }

    val aspect = COLLAGE_ASPECTS[aspectIndex.coerceIn(COLLAGE_ASPECTS.indices)]
    val background = COLLAGE_BACKGROUNDS[bgIndex.coerceIn(COLLAGE_BACKGROUNDS.indices)].color

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "模板拼图",
                subtitle = "ImageToolbox collages 源码直移 · 5000+ 布局",
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureHero(
                title = "选图 → 挑模板 → 拖拽微调 → 导出高清拼图",
                subtitle = "布局目录、拼图画布与手势引擎直接移植自 ImageToolbox 的 lib/collages（Apache-2.0），保留 1–100 张模板目录；本页单次最多 9 张以控制手机内存，全部本机处理不上传。",
                icon = Icons.Default.AutoAwesome,
                eyebrow = "拼图 · 开源移植",
            )

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("1. 选择图片", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            if (imageUris.isEmpty()) "未选择" else "${imageUris.size} 张",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Button(
                        onClick = { picker.launch("image/*") },
                        enabled = !exporting,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (imageUris.isEmpty()) "选择 2–9 张图片" else "重新选择图片")
                    }
                    Text(
                        "支持 JPG / PNG / WebP 等系统相册可读图片；重新选择会清空当前模板选择。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (imageUris.isNotEmpty()) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("2. 选择模板", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                when {
                                    layoutCount > 0 -> "$layoutCount 个模板"
                                    else -> "加载中…"
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        CollageTypeSelection(
                            imagesCount = imageUris.size,
                            value = collageType,
                            onValueChange = { collageType = it },
                            onLayoutCountChange = { layoutCount = it },
                            itemSize = 72.dp,
                            rowHeight = 72.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp),
                            loadingItem = {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                )
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        )
                        Text(
                            "模板来自上游 layouts_*.xz；已按图片张数自动筛选，点缩略图切换。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (imageUris.isNotEmpty()) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("3. 画布与样式", fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            COLLAGE_ASPECTS.forEachIndexed { index, item ->
                                MochiChip(
                                    label = item.label,
                                    selected = aspectIndex == index,
                                    onClick = { aspectIndex = index },
                                    enabled = !exporting,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            COLLAGE_BACKGROUNDS.forEachIndexed { index, item ->
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(item.color)
                                        .border(
                                            width = if (bgIndex == index) 3.dp else 1.dp,
                                            color = if (bgIndex == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = !exporting) { bgIndex = index }
                                )
                            }
                            Text(
                                "底色：${COLLAGE_BACKGROUNDS[bgIndex].name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("格间距 ${spacing.toInt()} dp", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = spacing,
                            onValueChange = { spacing = it.coerceIn(0f, 24f) },
                            valueRange = 0f..24f,
                            enabled = !exporting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("圆角 ${corner.toInt()} dp", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = corner,
                            onValueChange = { corner = it.coerceIn(0f, 48f) },
                            valueRange = 0f..48f,
                            enabled = !exporting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("4. 拼图预览", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (outputSize.isNotBlank()) {
                                Text("导出约 $outputSize", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (collageType.layoutId == null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect.ratio)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (imageUris.size < 2) "至少选择 2 张图片" else "请先在上方选择一个模板",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            androidx.compose.runtime.key(revision) {
                                Collage(
                                    images = imageUris,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(aspect.ratio)
                                        .clip(RoundedCornerShape(12.dp)),
                                    spacing = spacing,
                                    cornerRadius = corner,
                                    backgroundColor = background,
                                    collageCreationTrigger = exportRequested,
                                    collageType = collageType,
                                    aspectRatio = aspect.ratio,
                                    outputScaleRatio = 2f,
                                    maxImageZoom = 8f,
                                    onCollageCreated = { bitmap ->
                                        exportRequested = false
                                        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                                        pendingSave = PendingCollageSave(
                                            name = "qingfeng-collage-$stamp.png",
                                            bitmap = bitmap,
                                            width = bitmap.width,
                                            height = bitmap.height,
                                        )
                                        updateStatus("高清拼图已生成（${bitmap.width}×${bitmap.height}），请选择保存位置…")
                                        saver.launch("image/png")
                                    },
                                    onCollageCreationFailed = { error ->
                                        exportRequested = false
                                        exporting = false
                                        updateStatus("生成拼图失败：${error.message ?: "未知错误"}", true)
                                    },
                                    onOutputSizeChanged = { w, h -> outputSize = "${w}×${h}" },
                                    onImagesLoaded = {},
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (collageType.layoutId == null) {
                                    updateStatus("请先选择图片与一个拼图模板", true)
                                } else if (!exporting && !exportRequested) {
                                    exporting = true
                                    savedMessage = ""
                                    updateStatus("正在生成高清拼图（约 2× 预览尺寸）…")
                                    exportRequested = true
                                }
                            },
                            enabled = !exporting && !exportRequested && collageType.layoutId != null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (exporting) "正在生成 / 保存…" else "导出 PNG 高清拼图")
                        }
                        if (savedMessage.isNotBlank()) {
                            Text(savedMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("拼图支持能力", fontWeight = FontWeight.Bold)
                        listOf(
                            "5000+ 模板：按 1–100 张图片分组打包，选图后自动加载对应目录",
                            "自由手势：单指拖动图片、双指缩放与旋转、双击复位（由 FramePhotoLayout 原生手势处理）",
                            "样式：1:1 / 4:5 / 3:4 / 16:9 / 9:16 画布、格间距、圆角与 5 种底色",
                            "导出：以 2× 预览尺寸离屏渲染 PNG，通过系统文件选择器保存，不覆盖原图",
                        ).forEach { line ->
                            Text("· $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
