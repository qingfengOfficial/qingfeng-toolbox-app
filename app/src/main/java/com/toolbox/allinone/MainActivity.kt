package com.toolbox.allinone

import android.os.Bundle
import android.net.Uri
import android.annotation.SuppressLint
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.toolbox.allinone.core.feature.FeatureRegistry
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.db.NoteEntity
import com.toolbox.allinone.ui.MainScreen
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.theme.ToolboxTheme
import ui.feice.mochi.material3.MochiMaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExternalFileRequest(val uri: Uri, val token: Long)

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_ROUTE = "com.toolbox.allinone.widget.ROUTE"
    }

    private val externalFileRequest = mutableStateOf<ExternalFileRequest?>(null)
    private val initialRoute = mutableStateOf<String?>(null)
    private val routeRequestToken = mutableStateOf(0L)
    private var requestToken = 0L

    /** 每次外部/通知路由请求都递增 token，保证应用在前台时重复点同一条路由/同一通知仍会跳转。 */
    private fun requestRoute(raw: String?) {
        val route = sanitizeRoute(raw) ?: return
        routeRequestToken.value += 1L
        initialRoute.value = route
    }


    /**
     * Prefer the highest refresh mode available at the current physical resolution.
     * Android/OEM power policy may still cap the actual frame rate; this is a request,
     * not a guarantee that every device can render at 120 Hz.
     */
    @Suppress("DEPRECATION")
    private fun requestHighRefreshRateIfAvailable() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) return
        val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return
        val current = display.mode
        val target = display.supportedModes
            .asSequence()
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .filter { it.refreshRate >= 90f }
            .maxByOrNull { it.refreshRate }
            ?: return
        runCatching {
            val attributes = window.attributes
            attributes.preferredDisplayModeId = target.modeId
            attributes.preferredRefreshRate = target.refreshRate
            window.attributes = attributes
        }.onFailure {
            com.toolbox.allinone.core.AppLogger.w(this, "Performance", "high refresh mode request unavailable", it)
        }
    }

    @SuppressLint("WrongConstant")
    private fun persistIncomingUriPermission(intent: android.content.Intent, uri: Uri) {
        val requestedFlags = intent.flags and (android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if (requestedFlags == 0) return
        if (!com.toolbox.allinone.core.UriPermissionSupport.persist(this, uri, requestedFlags)) {
            com.toolbox.allinone.core.AppLogger.w(this, "FileTools", "persist URI permission unavailable")
        }
    }

    /**
     * 【安全】MainActivity 导出且接受外部 VIEW intent，widget/通知使用的 ROUTE extra
     * 必须做白名单校验，否则任意应用可把用户导航到任意内部路由（如密钥保管箱）。
     */
    private fun sanitizeRoute(raw: String?): String? {
        val route = raw?.trim().orEmpty()
        if (route.isEmpty()) return null
        // R142：白名单直接纳入全部类型路由，避免通知/自动化/小组件新增路由后
        // 忘记同步手写列表，出现「点了通知或卡片却打不开对应页面」。
        val allowed = FeatureRegistry.all.map { it.route } +
            FeatureRegistry.bottom.map { it.route } +
            QfTypedRoute.all.map { it.route } +
            listOf(
                "media_player", "file_share", "cloud_lan_share", "music", "records", "conversion",
                "tool_infrared", "battery", "exercise", "temperature", "widget_center", "music_library",
                "music_search", "music_rankings", "music_recommendations", "music_downloads",
                "reader_hub", "file_browser", "conversion_tasks", "tool_index", "global_search",
                com.toolbox.allinone.ui.QfRoutes.TOOL_COLLAGE_MAKER,
                com.toolbox.allinone.ui.QfRoutes.TOOL_DICTIONARY,
                com.toolbox.allinone.ui.QfRoutes.TOOL_HANZI_STROKES,
                com.toolbox.allinone.ui.QfRoutes.TOOL_OFFICE_LEGACY,
                com.toolbox.allinone.ui.QfRoutes.TOOL_CALENDAR_PAGER,
            )
        val lifeVoyageId = route.removePrefix(com.toolbox.allinone.ui.QfRoutes.LIFE_VOYAGE_PREFIX)
        val isLifeVoyage = route.startsWith(com.toolbox.allinone.ui.QfRoutes.LIFE_VOYAGE_PREFIX) &&
            lifeVoyageId in com.toolbox.allinone.ui.QfRoutes.LIFE_VOYAGE_TOOL_IDS
        val lifeSkillId = route.removePrefix(com.toolbox.allinone.ui.QfRoutes.LIFE_SKILL_PREFIX)
        val isLifeSkill = route.startsWith(com.toolbox.allinone.ui.QfRoutes.LIFE_SKILL_PREFIX) &&
            lifeSkillId in com.toolbox.allinone.ui.QfRoutes.LIFE_SKILL_TOOL_IDS
        return route.takeIf { it in allowed || isLifeVoyage || isLifeSkill }
    }

    private fun sharedStream(intent: Intent): Uri? {
        val value = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
        if (value != null) return value
        val list = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
        return list?.firstOrNull()
    }

    /** 接收其他应用的分享：文件交给文件工具，纯文本落到备忘录，避免静默丢弃。 */
    private fun handleSharedIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action != Intent.ACTION_SEND &&
            intent.action != Intent.ACTION_SEND_MULTIPLE &&
            intent.action != Intent.ACTION_PROCESS_TEXT
        ) return
        val stream = sharedStream(intent)
        if (stream != null) {
            persistIncomingUriPermission(intent, stream)
            requestToken += 1L
            externalFileRequest.value = ExternalFileRequest(stream, requestToken)
            return
        }
        val text = when (intent.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        }?.trim().orEmpty()
        if (text.isNotBlank()) saveSharedText(text)
    }

    private fun saveSharedText(text: String) {
        val now = System.currentTimeMillis()
        lifecycleScope.launch {
            val saved = runCatching {
                AppDatabase.get(applicationContext).noteDao().upsertAll(
                    listOf(
                        NoteEntity(
                            id = now,
                            title = "分享内容",
                            content = text.take(20_000),
                            category = "分享",
                            color = 0,
                            pinned = false,
                            createdAt = now,
                            modifiedAt = now,
                        )
                    )
                )
            }.isSuccess
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@MainActivity,
                    if (saved) "已保存到备忘录" else "分享内容保存失败",
                    Toast.LENGTH_SHORT
                ).show()
                if (saved) requestRoute("tool_memo")
            }
        }
    }

    private fun enterImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // 浮动胶囊导航必须是真正的悬浮层。Android 10+ 的对比度 scrim 如果保留，
        // 会在胶囊下方绘制一块随深浅色改变的长方形，视觉上像“胶囊外框/底板”。
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.isAppearanceLightNavigationBars = false
        controller.isAppearanceLightStatusBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        // 阅读页的音量键翻页：只在阅读界面注册了处理器时消费，其余页面保持系统音量行为。
        if (com.toolbox.allinone.reader.ReaderHardwareKeys.handler?.invoke(keyCode) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveFullscreen()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { uri ->
            persistIncomingUriPermission(intent, uri)
            requestToken += 1L
            externalFileRequest.value = ExternalFileRequest(uri, requestToken)
        }
        requestRoute(intent.getStringExtra("com.toolbox.allinone.widget.ROUTE"))
        handleSharedIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighRefreshRateIfAvailable()
        enterImmersiveFullscreen()
        intent?.data?.let { uri ->
            persistIncomingUriPermission(intent, uri)
            requestToken += 1L
            externalFileRequest.value = ExternalFileRequest(uri, requestToken)
        }
        requestRoute(sanitizeRoute(intent?.getStringExtra("com.toolbox.allinone.widget.ROUTE")))
        handleSharedIntent(intent)
        setContent {
            ToolboxTheme {
                // 全局组件库主题桥：只读取当前 MaterialTheme 映射给 mochi 控件，不改主题定义/配色/偏好键。
                MochiMaterialTheme(useMochiControls = true) {
                // 启动画面只留系统那一层（Android 12+ 的 windowSplashScreen*）：
                // 系统启动图标撤走时第一帧已经是主界面，不再叠一层自绘加载页。
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        MainScreen(
                            initialFileRequest = externalFileRequest.value,
                            initialRoute = initialRoute.value,
                            initialRouteToken = routeRequestToken.value
                        )
                    }
                    // 【启动自动更新检查】每次进入应用检查 GitHub 最新 release，有更新弹窗提示
                    com.toolbox.allinone.update.AutoUpdateDialog()
                    // 【上次闪退报告】崩溃时落盘，重新进入应用后弹出，可复制 / 另存 / 删除
                    com.toolbox.allinone.ui.components.CrashReportDialog()
                    // 【GitHub 加速探活弹窗】软件更新与云端音源下载共用：列出各线路延迟并自动选最低延迟
                    com.toolbox.allinone.update.GithubAccelProbeHost()
                }
                }
            }
        }
    }
}
