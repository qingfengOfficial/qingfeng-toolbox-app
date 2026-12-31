package com.toolbox.allinone.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.feature.reader.core.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 书源在线章节的翻页阅读界面。
 *
 * 之前这里是一列 `Text`（LazyColumn），正文里的 `<p>`、`</div>` 会被原样打印出来，
 * 也天然只能上下滑。现在走 Legado 分页引擎（HTML 分支把标签排成段落），并复用
 * `ReaderPreferences` 的主题与排版参数，和正式阅读器保持同一套观感。
 */
@Composable
internal fun OnlineChapterPager(
    content: String,
    chapterTitle: String,
    chapterIndex: Int,
    chapterCount: Int,
    preferences: ReaderPreferences,
    modifier: Modifier = Modifier,
    onReachEnd: () -> Unit = {},
    onReachStart: () -> Unit = {},
    onToggleChrome: () -> Unit = {},
) {
    val palette = readerPalette(preferences.theme)
    val background = palette.background
    val foreground = palette.foreground
    val status = rememberReaderStatus()
    // 在线章节同样跟着「字体族」走；导入的字体文件涉及 IO，这里只取内置字族。
    val onlineTypeface = remember(preferences.fontFamily) { preferences.fontFamily.toTypeface() }

    BoxWithConstraints(modifier.fillMaxSize().background(background)) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.toInt()
        val heightPx = with(density) { maxHeight.toPx() }.toInt()
        val marginPx = with(density) { preferences.horizontalMarginDp.dp.toPx() }
        val bandPx = if (preferences.showPageFurniture) with(density) { 26.dp.toPx() } else 0f
        val paddingPx = with(density) { 10.dp.toPx() } + bandPx
        val fontSizePx = with(density) { preferences.fontSizeSp.sp.toPx() }

        var pages by remember { mutableStateOf<List<ReaderPage>>(emptyList()) }
        var pagesContent by remember { mutableStateOf("") }
        var pageIndex by remember { mutableIntStateOf(0) }
        var loading by remember { mutableStateOf(true) }
        val listState = rememberLazyListState()

        LaunchedEffect(
            content, chapterIndex, chapterTitle, widthPx, heightPx, fontSizePx, foreground,
            preferences.theme, preferences.lineSpacing, preferences.paragraphSpacing,
            preferences.letterSpacing, preferences.horizontalMarginDp, preferences.firstLineIndent,
            preferences.textAlignment, preferences.showPageFurniture, preferences.fontFamily,
        ) {
            loading = true
            if (pagesContent != content) pageIndex = 0
            val newPages = withContext(Dispatchers.Default) {
                if (widthPx <= 0 || heightPx <= 0 || content.isBlank()) {
                    emptyList()
                } else {
                    runCatching {
                        ReaderLegadoPagination.paginateContent(
                            content = content,
                            chapterIndex = chapterIndex,
                            chapterTitle = chapterTitle,
                            viewportWidthPx = widthPx,
                            viewportHeightPx = heightPx,
                            horizontalMarginPx = marginPx,
                            verticalPaddingPx = paddingPx,
                            fontSizePx = fontSizePx,
                            lineSpacing = preferences.lineSpacing,
                            foregroundArgb = foreground.toArgb(),
                            typeface = onlineTypeface,
                            firstLineIndent = preferences.firstLineIndent,
                            alignment = preferences.textAlignment,
                            paragraphSpacing = preferences.paragraphSpacing,
                            letterSpacing = preferences.letterSpacing,
                        )
                    }.getOrDefault(emptyList())
                }
            }
            pages = newPages
            pagesContent = content
            pageIndex = pageIndex.coerceIn(0, newPages.lastIndex.coerceAtLeast(0))
            loading = false
        }

        if (content.isBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("本章没有正文", color = foreground.copy(alpha = 0.6f))
            }
            return@BoxWithConstraints
        }

        if (pages.isEmpty() || pagesContent != content) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loading) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = foreground.copy(alpha = 0.6f))
                        Text("正在排版…", color = foreground.copy(alpha = 0.55f), style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text("本章没有可排版的正文", color = foreground.copy(alpha = 0.6f))
                }
            }
            return@BoxWithConstraints
        }

        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                color = foreground.copy(alpha = 0.42f),
                trackColor = foreground.copy(alpha = 0.08f),
            )
        }

        val total = pages.size

        fun furnitureOf(page: ReaderPage): ReaderPageFurniture? {
            if (!preferences.showPageFurniture) return null
            val index = page.id.pageIndex.coerceIn(0, total - 1)
            val chapterPercent = if (total <= 1) 100 else (index * 100 / (total - 1)).coerceIn(0, 100)
            val bookPercent = if (chapterCount > 1) {
                (((chapterIndex + chapterPercent / 100f) / chapterCount) * 100f).toInt().coerceIn(0, 100)
            } else chapterPercent
            return ReaderPageFurniture(
                chapterTitle = chapterTitle,
                pageNumber = index + 1,
                pageCount = total,
                chapterPercent = chapterPercent,
                bookPercent = bookPercent,
                clock = status.first,
                batteryPercent = status.second,
            )
        }

        if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                itemsIndexed(pages, key = { _, page -> "${page.id.chapterIndex}-${page.id.pageIndex}" }) { _, page ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(with(density) { heightPx.toDp() })
                            .pointerInput(page.id) {
                                detectTapGestures { onToggleChrome() }
                            },
                    ) {
                        ReaderPaginatedSurface(
                            page = page,
                            typeface = onlineTypeface,
                            annotationBookKey = "online:$chapterIndex",
                            chapterText = content,
                            showSelectionToolbar = false,
                            furniture = furnitureOf(page),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                item {
                    Text(
                        "本章读完 · 点「下一章」继续",
                        color = foreground.copy(alpha = 0.4f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    )
                }
            }
            return@BoxWithConstraints
        }

        fun turn(forward: Boolean) {
            if (forward) {
                if (pageIndex < total - 1) pageIndex++ else onReachEnd()
            } else {
                if (pageIndex > 0) pageIndex-- else onReachStart()
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                // 点按分区：左 30% 上一页、右 30% 下一页、中间呼出工具栏。
                .pointerInput(total, pageIndex) {
                    detectTapGestures { offset ->
                        val fraction = offset.x / size.width
                        when {
                            fraction < 0.3f -> turn(false)
                            fraction > 0.7f -> turn(true)
                            else -> onToggleChrome()
                        }
                    }
                },
        ) {
            val mode = when (preferences.pageTurnMode) {
                ReaderPageTurnMode.SLIDE -> ReaderPageTurnMode.SLIDE
                ReaderPageTurnMode.TAP_ZONES -> ReaderPageTurnMode.TAP_ZONES
                else -> ReaderPageTurnMode.COVER
            }
            ReaderPageTurnSurface(
                pages = pages,
                pageIndex = pageIndex.coerceIn(0, total - 1),
                mode = mode,
                background = background,
                canTurn = { forward -> if (forward) pageIndex < total - 1 else pageIndex > 0 },
                onTurn = { forward -> turn(forward) },
            ) { page ->
                ReaderPaginatedSurface(
                    page = page,
                    typeface = onlineTypeface,
                    annotationBookKey = "online:$chapterIndex",
                    chapterText = content,
                    showSelectionToolbar = false,
                    furniture = furnitureOf(page),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (pageIndex >= total - 1 && chapterIndex < chapterCount - 1) {
                TextButton(
                    onClick = onReachEnd,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp),
                ) {
                    Text(
                        "本章完 · 下一章",
                        color = foreground.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Text(
            "${pageIndex + 1} / $total",
            color = foreground.copy(alpha = 0.38f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
        )
    }
}
