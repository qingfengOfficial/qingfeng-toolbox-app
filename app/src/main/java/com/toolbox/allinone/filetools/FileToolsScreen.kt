package com.toolbox.allinone.filetools

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Transform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.toolbox.allinone.filetools.panresolver.PanResolverScreen
import com.toolbox.allinone.ui.screens.MergedToolTabBar
import com.toolbox.allinone.ui.screens.WorkspaceTab

/**
 * 文件与文档合并工作台。
 *
 * 旧版进入后先给 13 张「文件浏览 / PDF / 图片 / Excel / 扫描…」入口卡，
 * 等于主界面合并一次、点开又出现多个功能入口。现在直接落到「文件」页
 * （MT 风格双栏文件管理），其余能力收敛为底部页签原地切换，不再出现二级入口列表。
 */
@Composable
fun FileToolsScreen(
    navController: NavController,
    initialUri: Uri? = null,
    initialUriToken: Long? = null,
) {
    var handledInitial by rememberSaveable(initialUriToken) { mutableStateOf(false) }
    LaunchedEffect(initialUri, initialUriToken) {
        val uri = initialUri ?: return@LaunchedEffect
        if (handledInitial) return@LaunchedEffect
        handledInitial = true
        navController.navigate(FileViewerRoute.create(uri)) { launchSingleTop = true }
    }

    val tabs = listOf(
        WorkspaceTab("文件", Icons.Default.FolderOpen, "file_browser"),
        WorkspaceTab("PDF", Icons.Default.PictureAsPdf, "tool_pdf"),
        WorkspaceTab("图片", Icons.Default.PhotoLibrary, "tool_image"),
        WorkspaceTab("Excel", Icons.Default.TableChart, "tool_excel_pdf"),
        WorkspaceTab("扫描", Icons.Default.Description, "tool_doc_scan"),
        WorkspaceTab("批处理", Icons.Default.MoreTime, "batch_tasks"),
        WorkspaceTab("转换", Icons.Default.Transform, "conversion_tasks"),
        WorkspaceTab("清理", Icons.Default.CleaningServices, "file_cleaner"),
        WorkspaceTab("分析", Icons.Default.Analytics, "file_insights"),
        WorkspaceTab("快传", Icons.Default.Share, "file_share"),
        WorkspaceTab("网盘", Icons.Default.CloudDownload, "pan_resolver"),
        WorkspaceTab("APK", Icons.Default.Android, "file_apk_analyzer"),
    )
    var selectedRoute by rememberSaveable { mutableStateOf(tabs.first().route) }
    val current = tabs.firstOrNull { it.route == selectedRoute } ?: tabs.first()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(current.route) {
                FileWorkspaceContent(navController, current.route)
            }
        }
        MergedToolTabBar(
            tabs = tabs,
            selectedRoute = current.route,
            onSelect = { selectedRoute = it.route },
        )
    }
}

@Composable
private fun FileWorkspaceContent(navController: NavController, route: String) {
    when (route) {
        "file_browser" -> FileBrowserScreen(navController)
        "tool_pdf" -> PdfToolboxScreen(navController)
        "tool_image" -> ImageToolboxScreen(navController)
        "tool_excel_pdf" -> ExcelPdfScreen(navController)
        "tool_doc_scan" -> DocScanScreen(navController)
        "batch_tasks" -> BatchTaskScreen(navController)
        "conversion_tasks" -> ConversionTaskScreen(navController)
        "file_cleaner" -> FileCleanerScreen(navController)
        "file_insights" -> FileInsightsScreen(navController)
        "file_share" -> LocalTransferCenterScreen(navController)
        "pan_resolver" -> PanResolverScreen(navController)
        "file_apk_analyzer" -> ApkAnalyzerScreen(navController)
    }
}