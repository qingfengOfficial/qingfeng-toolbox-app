package com.toolbox.allinone.imageviewer

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem

/**
 * 全屏看图页：黑底、双指缩放/双击放大、左右切换与缩略条、旋转、存相册、分享、信息面板。
 * 同目录清单来自 [ImageGalleryStore]，拿不到就退回单图。
 */
@Composable
fun ImageViewerScreen(navController: NavController, uri: Uri) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loader = remember(context) { AppImageLoader.get(context) }

    val storedGallery = remember(uri) { ImageGalleryStore.snapshot() }
    val gallery = remember(uri) {
        val hit = storedGallery.indexOfFirst { it.uri == uri }
        if (hit >= 0) {
            storedGallery
        } else {
            listOf(GalleryImage(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "图片"))
        }
    }
    var index by remember(uri) {
        mutableIntStateOf(gallery.indexOfFirst { it.uri == uri }.coerceAtLeast(0))
    }
    val current = gallery[index.coerceIn(0, gallery.lastIndex.coerceAtLeast(0))]

    val zoomState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 5f))
    var rotation by remember(current.uri) { mutableIntStateOf(0) }
    var chromeVisible by remember { mutableStateOf(true) }
    var facts by remember(current.uri) { mutableStateOf<ImageFacts?>(null) }
    var infoVisible by remember { mutableStateOf(false) }
    var menuVisible by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(current.uri) {
        facts = ImageProbe.read(context, current.uri)
        zoomState.resetZoom()
    }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            message = null
        }
    }

    fun share() {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = facts?.mime ?: "image/*"
                putExtra(Intent.EXTRA_STREAM, current.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享图片"))
        }.onFailure { message = "系统暂不支持分享这张图片" }
    }

    fun openExternal() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(current.uri, facts?.mime ?: "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure { message = "没有能打开这张图片的应用" }
    }

    fun saveToGallery() {
        if (saving) return
        saving = true
        scope.launch {
            val name = current.name
            val extension = ImageMeta.extensionOf(name).ifBlank { "jpg" }
            val result = ImageSaveSupport.saveToGallery(
                context = context,
                source = current.uri,
                baseName = ImageMeta.baseName(name),
                extension = extension,
                mimeType = facts?.mime ?: ImageMeta.mimeOf(extension),
            )
            saving = false
            message = when (result) {
                is ImageSaveResult.Success -> "已保存到 清风工具箱/photos：${result.displayName}"
                is ImageSaveResult.Failure -> "保存失败：${result.message}"
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(current.uri)
                .size(3072, 3072)
                .crossfade(true)
                .build(),
            contentDescription = current.name,
            imageLoader = loader,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .zoomable(
                    state = zoomState,
                    onClick = { chromeVisible = !chromeVisible },
                ),
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                }
            },
            success = {
                SubcomposeAsyncImageContent(
                    Modifier.fillMaxSize().graphicsLayer(rotationZ = rotation.toFloat())
                )
            },
            error = {
                DecodeErrorPanel(
                    name = current.name,
                    mime = facts?.mime ?: "未知类型",
                    onOpenExternal = { openExternal() },
                )
            },
        )

        AnimatedVisibility(visible = chromeVisible, enter = fadeIn(), exit = fadeOut()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, "返回", tint = Color.White)
                }
                val shownFacts = facts
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        current.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${index + 1} / ${gallery.size}" + if (shownFacts != null) " · ${shownFacts.width}×${shownFacts.height}" else "",
                        color = Color.White.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { infoVisible = true }) {
                    Icon(Icons.Default.Info, "图片信息", tint = Color.White)
                }
                IconButton(onClick = { rotation = (rotation + 90) % 360 }) {
                    Icon(Icons.Default.RotateRight, "旋转 90°", tint = Color.White)
                }
                IconButton(onClick = { saveToGallery() }, enabled = !saving) {
                    if (saving) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.SaveAlt, "保存到 清风工具箱/photos", tint = Color.White)
                    }
                }
                Box {
                    IconButton(onClick = { menuVisible = true }) {
                        Icon(Icons.Default.MoreVert, "更多", tint = Color.White)
                    }
                    QfDropdownMenu(expanded = menuVisible, onDismissRequest = { menuVisible = false }) {
                        QfDropdownMenuItem(
                            text = { Text("分享") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { menuVisible = false; share() },
                        )
                        QfDropdownMenuItem(
                            text = { Text("系统打开") },
                            leadingIcon = { Icon(Icons.Default.OpenInNew, null) },
                            onClick = { menuVisible = false; openExternal() },
                        )
                        QfDropdownMenuItem(
                            text = { Text("重置缩放") },
                            onClick = {
                                menuVisible = false
                                scope.launch { zoomState.resetZoom() }
                            },
                        )
                        HorizontalDivider()
                        QfDropdownMenuItem(
                            text = { Text("在图片工具箱处理") },
                            onClick = {
                                menuVisible = false
                                navController.navigateTyped(QfTypedRoute.ImageToolbox)
                            },
                        )
                    }
                }
            }
        }

        if (gallery.size > 1) {
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                PageArrow(Icons.Default.ChevronLeft, "上一张") {
                    index = ImageMeta.nextIndex(index, -1, gallery.size)
                }
            }
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                PageArrow(Icons.Default.ChevronRight, "下一张") {
                    index = ImageMeta.nextIndex(index, 1, gallery.size)
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
                .padding(top = 20.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(visible = chromeVisible, enter = fadeIn(), exit = fadeOut()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        buildString {
                            append(index + 1)
                            append(" / ")
                            append(gallery.size)
                            facts?.let {
                                append(" · ")
                                append(ImageMeta.aspectLabel(it.width, it.height))
                                append(" · ")
                                append(ImageMeta.megapixels(it.width, it.height))
                                if (it.bytes > 0) {
                                    append(" · ")
                                    append(formatBytes(it.bytes))
                                }
                            }
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val hint = facts?.let {
                        when {
                            ImageMeta.isLongImage(it.width, it.height) -> "长图 · 双击放大后上下拖动查看"
                            ImageMeta.isPanorama(it.width, it.height) -> "全景图 · 双击放大后左右拖动查看"
                            else -> "双指缩放 · 双击放大 · 单击隐藏工具栏"
                        }
                    }
                    if (hint != null) {
                        Text(hint, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (gallery.size > 1) {
                AnimatedVisibility(visible = chromeVisible, enter = fadeIn(), exit = fadeOut()) {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(gallery, key = { _, item -> item.uri.toString() }) { i, item ->
                            val selected = i == index
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(context).data(item.uri).size(128, 128).build(),
                                contentDescription = item.name,
                                imageLoader = loader,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .clickable { index = i },
                                loading = {},
                                error = {},
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (infoVisible) {
        AlertDialog(
            onDismissRequest = { infoVisible = false },
            title = { Text("图片信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("名称", current.name)
                    InfoRow("尺寸", facts?.let { "${it.width} × ${it.height}" } ?: "读取中…")
                    InfoRow("比例", facts?.let { "${ImageMeta.aspectLabel(it.width, it.height)} · ${ImageMeta.megapixels(it.width, it.height)}" } ?: "—")
                    InfoRow("类型", facts?.mime ?: "未知")
                    InfoRow("大小", facts?.let { formatBytes(it.bytes) } ?: "—")
                    InfoRow("形态", facts?.let {
                        when {
                            ImageMeta.isLongImage(it.width, it.height) -> "长图"
                            ImageMeta.isPanorama(it.width, it.height) -> "全景图"
                            else -> "常规"
                        }
                    } ?: "—")
                    InfoRow("旋转", "$rotation°")
                    InfoRow("保存位置", ImageSaveSupport.albumPathLabel())
                }
            },
            confirmButton = { TextButton(onClick = { infoVisible = false }) { Text("关闭") } },
            dismissButton = { TextButton(onClick = { infoVisible = false; saveToGallery() }) { Text("保存到 photos") } },
        )
    }
}

@Composable
private fun PageArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .size(48.dp)
            .background(Color.Black.copy(alpha = 0.38f), CircleShape)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun DecodeErrorPanel(
    name: String,
    mime: String,
    onOpenExternal: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.BrokenImage, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(14.dp))
        Text("无法解码这张图片", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "$name · $mime\n可能是 SVG / AVIF / HEIC 等设备不支持的格式，或文件已损坏。",
            color = Color.White.copy(alpha = 0.68f),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onOpenExternal) {
            Text("交给系统打开", color = Color.White)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "未知大小"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1 -> String.format("%.2f MB", mb)
        kb >= 1 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}
