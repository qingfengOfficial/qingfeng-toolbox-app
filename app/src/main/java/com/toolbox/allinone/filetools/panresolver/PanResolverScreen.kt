package com.toolbox.allinone.filetools.panresolver

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.yunx.app.ui.MainScreen

/**
 * 清风网盘解析工作台入口。
 * YunX 继续提供解析/账号/下载等业务核心，但直接作为 Compose 内容嵌入清风导航，
 * 共享清风工具箱的主题与导航返回，不再额外启动 YunX Activity 或展示重复启动页。
 */
@Composable
fun PanResolverScreen(navController: NavController) {
    MainScreen(
        embeddedInToolbox = true,
        onExitEmbedded = { navController.popBackStack() },
    )
}
