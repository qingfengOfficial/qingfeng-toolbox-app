package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiLabeledIconButton
import ui.feice.mochi.basic.MochiLoadingButton
import ui.feice.mochi.basic.MochiMessageBubble
import ui.feice.mochi.basic.MochiMessageRow
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiStat
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.basic.MochiStepper
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.content.MochiExpandableText
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListInputRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiLoadMore
import ui.feice.mochi.list.MochiLoadMoreState
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.markdown.MochiMarkdown
import ui.feice.mochi.nothing.MochiNothingTheme
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiDateRangeField
import ui.feice.mochi.theme.MochiTheme
import com.toolbox.allinone.ui.theme.QfTopAppBar

/**
 * R127：接入上游 Apache-2.0 Compose 组件库（核心库与全部已发布子模块）后的真实组件图册。
 * 页面外层保留应用现有 Material 3 主题，通过桥接层把宿主配色、字阶、圆角映射给组件库；
 * iOS 与点阵外观卡片则分别用对应主题包裹，验证子模块可用。
 */
@Composable
fun MochiGalleryScreen(onBack: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val toast = rememberMochiToastState()

    MochiMaterialTheme(useMochiControls = true) {
        Scaffold(
            topBar = {
                QfTopAppBar(
                    title = { M3Text("设计组件图册", fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item { GalleryIntro() }
                item { GalleryOverview() }
                item { GalleryButtons(toast) }
                item { GalleryListDemo(toast) }
                item { GalleryControls() }
                item { GallerySliderProgress() }
                item { GalleryInputFeedback(toast) }
                item { GalleryPrivacyIcons() }
                item { GalleryIosPanel(dark) }
                item { GalleryNothingPanel(dark) }
                item { GalleryMainAdditions(toast) }
                item { GalleryMarkdown(toast) }
                item { GalleryCatalog() }
            }
        }
        MochiToastHost(toast)
    }
}

@Composable
private fun GalleryIntro() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        M3Text("官方组件库 0.7.0（Apache-2.0）", fontWeight = FontWeight.SemiBold)
        M3Text(
            "核心库与 6 个已发布子模块通过官方依赖接入，未发布到 Maven 的 Markdown 富文本子模块与 main 分支 7 个新增组件以源码方式适配。以下均为真实组件交互，不是静态示意图。",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GalleryOverview() {
    var saved by remember { mutableIntStateOf(9) }
    MochiListSection(header = "主题与读数", footer = "颜色、圆角与文字自动沿用当前应用主题。") {
        MochiListRow(title = "组件文档", value = "60 份")
        MochiListRow(title = "接入模块", value = "7 官方 + 1 源码")
        MochiListRow(title = "新增组件", value = "7 个")
        MochiListRow(title = "上游版本", value = "0.7.0")
        MochiListRow(
            title = "更新徽标",
            subtitle = "数字变化时带弹跳与方向提示",
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MochiBadge(saved.toString())
                    MochiBadge("")
                }
            },
            onClick = { saved = if (saved >= 99) 1 else saved + 1 }
        )
    }
}

@Composable
private fun GalleryButtons(toast: MochiToastState) {
    var loading by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(2) }
    val scope = rememberCoroutineScope()
    MochiListSection(header = "按钮与加载", footer = "按下会略微放大并发光，拖出按钮再松手不会触发点击。") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiButton(onClick = { toast.show("已触发主操作") }) { MochiText("主要按钮") }
                MochiButton(
                    onClick = { toast.show("已触发次要操作") },
                    style = MochiButtonStyle.Tonal
                ) { MochiText("次要按钮") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiButton(
                    onClick = { toast.show("已触发描边操作") },
                    style = MochiButtonStyle.Outlined
                ) { MochiText("描边按钮") }
                MochiButton(
                    onClick = { toast.showUndo(title = "示例项目已移除", actionLabel = "撤销") { toast.show("已撤销") } },
                    style = MochiButtonStyle.Text
                ) { MochiText("撤销提示") }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiButton(
                    onClick = {
                        loading = true
                        scope.launch {
                            delay(1600)
                            loading = false
                            toast.show("处理完成")
                        }
                    },
                    enabled = !loading
                ) { MochiText(if (loading) "处理中…" else "开始处理") }
                MochiProgressRing(
                    progress = if (loading) null else 0.65f,
                    size = 30.dp
                )
                MochiStepper(value = count, onValueChange = { count = it }, range = 0..20)
            }
        }
    }
}

@Composable
private fun GalleryListDemo(toast: MochiToastState) {
    var wifi by remember { mutableStateOf(true) }
    var autoSync by remember { mutableStateOf(false) }
    MochiListSection(header = "分组列表", footer = "行高、分隔线、开关与点击态由组件库统一。") {
        MochiListRow(
            title = "无线局域网",
            subtitle = "已连接 清风办公",
            value = "已连接",
            chevron = true,
            leading = { MochiLucideIcon("wifi", contentDescription = null) },
            onClick = { toast.show("打开无线局域网设置") }
        )
        MochiListRow(
            title = "无线网络总开关",
            trailing = { MochiSwitch(checked = wifi, onCheckedChange = { wifi = it }) }
        )
        MochiListRow(
            title = "自动同步",
            subtitle = "仅在充电且连接无线网络时进行",
            trailing = { MochiSwitch(checked = autoSync, onCheckedChange = { autoSync = it }) }
        )
        MochiListRow(
            title = "已完成 3 项",
            value = "查看",
            chevron = true,
            onClick = { toast.show("共 3 项已完成") }
        )
        MochiListButton(
            text = "清除缓存",
            destructive = true,
            onClick = {
                toast.showUndo(title = "缓存已清理", actionLabel = "撤销") { toast.show("已撤销") }
            }
        )
    }
}

@Composable
private fun GalleryControls() {
    var segment by remember { mutableIntStateOf(0) }
    var offline by remember { mutableStateOf(true) }
    var cloud by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(true) }
    MochiListSection(header = "选择控件", footer = "分段选择、筛选标签与复选框都带弹簧过渡。") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MochiSegmentedControl(
                selectedIndex = segment,
                onSelect = { segment = it },
                items = persistentListOf("浅色", "深色", "自动")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiChip(
                    label = "离线可用",
                    selected = offline,
                    onClick = { offline = !offline },
                    showCheck = true
                )
                MochiChip(
                    label = "云端同步",
                    selected = cloud,
                    onClick = { cloud = !cloud },
                    showCheck = true
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiCheckbox(checked = checked, onCheckedChange = { checked = it })
                MochiText(
                    "记住当前选择",
                    style = MochiTheme.textStyles.body,
                    color = MochiTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun GallerySliderProgress() {
    var level by remember { mutableFloatStateOf(0.45f) }
    MochiListSection(header = "滑块与进度", footer = "圆钮拖动时会拉长并随行程混色。") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MochiSlider(
                value = level,
                onValueChange = { level = it },
                modifier = Modifier.fillMaxWidth()
            )
            MochiWavyProgressBar(progress = level, modifier = Modifier.fillMaxWidth())
            MochiTaskProgressCard(
                title = "正在整理离线音源",
                progress = level,
                status = "已完成 ${(level * 100).toInt()}%",
                rate = "约 2 秒"
            )
        }
    }
}

@Composable
private fun GalleryInputFeedback(toast: MochiToastState) {
    var query by remember { mutableStateOf("") }
    var dialogVisible by remember { mutableStateOf(false) }
    MochiListSection(header = "输入与反馈") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MochiTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "输入关键词，右侧可一键清除",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiButton(onClick = { dialogVisible = true }) { MochiText("打开对话框") }
                MochiButton(
                    onClick = { toast.show(title = "已保存", subtitle = "设置会在下次启动生效") },
                    style = MochiButtonStyle.Tonal
                ) { MochiText("顶部提示") }
            }
        }
    }
    MochiDialog(
        visible = dialogVisible,
        onDismissRequest = { dialogVisible = false },
        title = "应用新的外观？",
        message = "新的外观会立即作用于当前页面，之后可在设置里随时更换。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("应用", MochiDialogActionRole.Primary) { toast.show("已应用外观") }
        )
    )
}

@Composable
private fun GalleryPrivacyIcons() {
    var hidden by remember { mutableStateOf(false) }
    MochiListSection(header = "隐私遮罩与图标", footer = "遮罩隐藏时拦截点击，再次点击恢复；图标为内置 Lucide 图标集。") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MochiPrivacyBox(
                hidden = hidden,
                modifier = Modifier.fillMaxWidth(),
                onClick = { hidden = !hidden }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiTheme.shapes.large)
                        .background(MochiTheme.colorScheme.surfaceContainerHighest)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MochiText(
                        "隐私内容示例",
                        style = MochiTheme.textStyles.headlineSmall,
                        color = MochiTheme.colorScheme.onSurface
                    )
                    MochiText(
                        "这是一段在应用切换或隐藏时会被遮罩代替的文本。",
                        style = MochiTheme.textStyles.body,
                        color = MochiTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiLucideIcon("house", contentDescription = "主页")
                MochiLucideIcon("search", contentDescription = "搜索")
                MochiLucideIcon("heart", contentDescription = "收藏")
                MochiLucideIcon("settings", contentDescription = "设置")
                MochiButton(
                    onClick = { hidden = !hidden },
                    style = MochiButtonStyle.Tonal
                ) { MochiText(if (hidden) "显示隐私内容" else "遮挡隐私内容") }
            }
        }
    }
}

@Composable
private fun GalleryIosPanel(dark: Boolean) {
    var enabled by remember { mutableStateOf(true) }
    var level by remember { mutableFloatStateOf(0.6f) }
    MochiIosTheme(isDark = dark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MochiTheme.shapes.extraLarge)
                .background(MochiTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MochiText(
                "iOS 外观子模块",
                style = MochiTheme.textStyles.headlineSmall,
                color = MochiTheme.colorScheme.onBackground
            )
            MochiText(
                "同一套组件换用 iOS 配色与玻璃材质，组件写法保持不变。",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant
            )
            MochiListSection {
                MochiListRow(
                    title = "无线局域网",
                    value = "已连接",
                    chevron = true
                )
                MochiListRow(
                    title = "隔空投送",
                    trailing = { MochiSwitch(checked = enabled, onCheckedChange = { enabled = it }) }
                )
            }
            MochiSlider(
                value = level,
                onValueChange = { level = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiButton(onClick = { enabled = !enabled }) { MochiText("继续") }
                MochiLucideIcon("share", contentDescription = "分享", tint = MochiTheme.colorScheme.primary)
                MochiBadge("2")
            }
        }
    }
}

@Composable
private fun GalleryNothingPanel(dark: Boolean) {
    var enabled by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0.35f) }
    MochiNothingTheme(isDark = dark) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MochiTheme.shapes.extraLarge)
                .background(MochiTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MochiText(
                "点阵外观子模块",
                style = MochiTheme.textStyles.headlineSmall,
                color = MochiTheme.colorScheme.onBackground
            )
            MochiText(
                "黑白灰配色、红色选中态，适合作为高对比度外观候选。",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant
            )
            MochiListSection {
                MochiListRow(
                    title = "点阵图标",
                    value = "已启用",
                    chevron = true
                )
                MochiListRow(
                    title = "高亮选中",
                    trailing = { MochiSwitch(checked = enabled, onCheckedChange = { enabled = it }) }
                )
            }
            MochiSlider(
                value = level,
                onValueChange = { level = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiButton(onClick = { enabled = !enabled }) { MochiText("切换") }
                MochiLucideIcon("circle", contentDescription = "状态", tint = MochiTheme.colorScheme.primary)
                MochiBadge("R")
            }
        }
    }
}

/**
 * R129：演示从上游 main 分支源码适配进工程的 7 个新增组件：
 * 加载按钮、读数与读数行、消息气泡、可展开文字、加载更多、列表输入行、日期范围。
 */
@Composable
private fun GalleryMainAdditions(toast: MochiToastState) {
    var loading by remember { mutableStateOf(false) }
    var clicks by remember { mutableIntStateOf(3) }
    var inputValue by remember { mutableStateOf("24") }
    var loadState by remember { mutableStateOf<MochiLoadMoreState>(MochiLoadMoreState.Idle) }
    var loadedPages by remember { mutableIntStateOf(1) }
    var rangeStart by remember { mutableStateOf<MochiDate?>(null) }
    var rangeEnd by remember { mutableStateOf<MochiDate?>(null) }

    LaunchedEffect(loading) {
        if (loading) {
            delay(1200)
            loading = false
            toast.show("加载完成")
        }
    }
    LaunchedEffect(loadState) {
        if (loadState == MochiLoadMoreState.Loading) {
            delay(900)
            loadedPages += 1
            loadState = if (loadedPages >= 3) MochiLoadMoreState.End else MochiLoadMoreState.Idle
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MochiListSection(
            header = "带标签图标按钮",
            footer = "圆形图标按钮下方带一行标签，整格可点；并排时等宽排列，禁用态一起变淡。"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                MochiLabeledIconButton(
                    onClick = { toast.show("已分享") },
                    label = "分享",
                    modifier = Modifier.weight(1f),
                ) { MochiLucideIcon("share", contentDescription = null) }
                MochiLabeledIconButton(
                    onClick = { toast.show("开始下载") },
                    label = "下载",
                    modifier = Modifier.weight(1f),
                ) { MochiLucideIcon("download", contentDescription = null) }
                MochiLabeledIconButton(
                    onClick = { toast.show("更多操作") },
                    label = "更多",
                    modifier = Modifier.weight(1f),
                ) { MochiLucideIcon("settings", contentDescription = null) }
            }
        }
        MochiListSection(
            header = "加载按钮与读数",
            footer = "点击加载按钮会转圈并禁止重复点击；读数数字变化时逐位滚动，读数行自动换行对齐。"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MochiLoadingButton(
                        onClick = { loading = true },
                        text = "开始处理",
                        loading = loading,
                        loadingText = "处理中"
                    )
                    MochiButton(
                        onClick = { toast.show("点击次数可累加") },
                        style = MochiButtonStyle.Outlined
                    ) { MochiText("提示") }
                }
                MochiStatRow(Modifier.fillMaxWidth()) {
                    MochiStat(
                        value = clicks.toString(),
                        label = "点击次数",
                        unit = "次",
                        onClick = { clicks += 1 }
                    )
                    MochiStat(value = "24", label = "延迟", unit = "ms")
                    MochiStat(value = "99.9", label = "可用率", unit = "%")
                }
            }
        }
        MochiListSection(
            header = "消息气泡与可展开文字",
            footer = "气泡宽度贴合文字；可展开文字超过两行后淡出，支持展开全文与收起。"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MochiMessageRow(outgoing = false) {
                    MochiMessageBubble(
                        text = "这是一条收到的消息，气泡宽度会贴合文字。",
                        outgoing = false
                    )
                }
                MochiMessageRow(outgoing = true, status = "已送达") {
                    MochiMessageBubble(
                        text = "这是一条发出的消息。",
                        outgoing = true
                    )
                }
                MochiExpandableText(
                    text = "这是一段用于演示可展开文字组件的长文本。它会在折叠时只显示前两行，" +
                        "超出部分柔和淡出；点击展开全文后显示完整内容，并可以再次收起。" +
                        "收起状态下保留操作入口，展开与收起过程使用弹簧过渡。",
                    expandLabel = "展开全文",
                    collapseLabel = "收起",
                    collapsedLines = 2
                )
            }
        }
        MochiListSection(
            header = "加载更多",
            footer = "演示空闲、加载、加载失败与全部加载完四种状态，高度保持不变不跳动。"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MochiLoadMore(
                    state = loadState,
                    onLoadMore = {
                        if (loadState is MochiLoadMoreState.Failed) loadedPages = 1
                        loadState = MochiLoadMoreState.Loading
                    },
                    retryText = "重试",
                    loadText = "加载下一页",
                    loadingText = "正在加载",
                    endText = "没有更多了"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiChip(
                        label = "模拟失败",
                        selected = false,
                        onClick = { loadState = MochiLoadMoreState.Failed("网络已断开") }
                    )
                    MochiChip(
                        label = "重置",
                        selected = false,
                        onClick = {
                            loadedPages = 1
                            loadState = MochiLoadMoreState.Idle
                        }
                    )
                }
            }
        }
        MochiListSection(
            header = "列表输入行",
            footer = "点击列表行弹出输入对话框，输入为空或超出范围时不能确认。"
        ) {
            MochiListInputRow(
                title = "端口号",
                value = inputValue,
                onConfirm = {
                    inputValue = it
                    toast.show("已保存端口 $it")
                },
                valueText = "$inputValue（1–65535）",
                placeholder = "请输入端口",
                validate = { v -> if (v.toIntOrNull() in 1..65535) null else "请输入 1 到 65535" }
            )
        }
        MochiListSection(
            header = "日期范围",
            footer = "点击日期胶囊打开月历，依次选择起点与终点；选完两端后回调并显示区间。"
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                MochiDateRangeField(
                    start = rangeStart,
                    end = rangeEnd,
                    onRangeChange = { start, end ->
                        rangeStart = start
                        rangeEnd = end
                        toast.show("已选择日期范围")
                    },
                    onClear = {
                        rangeStart = null
                        rangeEnd = null
                    }
                )
            }
        }
    }
}

private val GalleryMarkdownSample = """
# Markdown 富文本

## 标题与行内格式

普通段落，支持 **加粗**、*斜体*、~~删除线~~、`行内代码` 与 [示例链接](https://example.com)。

## 列表与任务清单

- 无序列表项
- 支持缩进与嵌套

1. 有序第一步
2. 有序第二步

- [x] 已完成任务清单
- [ ] 待办任务清单

> 引用块：上游未发布到 Maven 时，按源码引入也能保持同样的渲染效果。

## 代码块与表格

```kotlin
val mode = "markdown"
val version = "0.7.0"
```

| 能力 | 状态 |
| --- | --- |
| 标题与列表 | 已支持 |
| 表格与代码块 | 已支持 |
""".trimIndent()

/**
 * R128：演示源码引入的 Markdown 富文本子模块，内容覆盖标题、行内格式、列表、
 * 任务清单、引用、代码块、表格与链接；点击链接由图册拦截提示，不拉起浏览器。
 */
@Composable
private fun GalleryMarkdown(toast: MochiToastState) {
    MochiListSection(
        header = "Markdown 富文本",
        footer = "上游未发布到 Maven 的 Markdown 子模块，已按 Apache-2.0 源码引入；支持标题、列表、任务清单、引用、代码块、表格与链接。"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            MochiMarkdown(
                text = GalleryMarkdownSample,
                onLinkClick = { url ->
                    toast.show("已拦截链接", url)
                    true
                }
            )
        }
    }
}

@Composable
private fun GalleryCatalog() {
    val groups = listOf(
        "导航" to "标题与搜索、标签栏、页内标签、侧边栏、常驻侧栏、桌面窗口、列表与详情、分步引导、工具栏",
        "列表" to "分组与编辑索引、加载更多、可编辑网格、刷新与进度、任务进度卡、跑马灯、滚动效果",
        "操作" to "按钮与按钮组、加载按钮、选择芯片、分段选择、开关与复选框及三态选择、单选按钮、M3 控件",
        "数值" to "横向与竖向滑块、强度调整条、步进器",
        "输入" to "文本框、整数输入、候选输入、输入坞与附件、聊天气泡、编辑菜单",
        "菜单" to "下拉菜单、上下文菜单与预览、弹出层与轮盘菜单",
        "反馈" to "对话框、提示队列与撤销横幅、工具提示、通知堆叠",
        "面板" to "底部面板与懒加载列表、分享、浏览器",
        "选择器" to "滚筒与日期时间、日期范围、日历、颜色、选择卡片",
        "展示" to "轮播、灯箱与焦点镜头、徽标与头像仪表、日志、读数、可展开文字、Markdown 富文本、图表",
        "图形" to "图标、符号效果、隐私遮罩、形状与变形、实色容器与分隔线"
    )
    MochiListSection(
        header = "组件目录（60 份文档）",
        footer = "核心库与 6 个已发布子模块均随依赖接入；Markdown 富文本子模块未发布到 Maven，已按上游源码引入（Apache-2.0）。"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            groups.forEach { (category, items) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MochiText(
                        category,
                        style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = MochiTheme.colorScheme.onSurface
                    )
                    MochiText(
                        items,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}