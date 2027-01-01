package com.toolbox.allinone.media

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped


import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale

/**
 * 音乐模块总容器：5 tab（发现/歌单/本地/收藏/我的）切换，顶部统一液态玻璃悬浮栏 + 底部悬浮胶囊导航。
 * 内容区占满全屏，顶栏/底栏悬浮覆盖在内容之上（真悬浮窗式）。
 *
 * 液态玻璃：半透明 MobiGlass.brush 渐变底 + 白色高光边缘（60% 半透明，背后内容透出，
 * 不使用 haze 模糊层——Haze 在悬浮层会产生白色打底）。
 *
 * 返回键行为：一次返回直接退出音乐模块（不劫持去切 tab）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicHomeScreen(
    navController: NavController,
    container: AppContainer,
) {
    // 音乐主题完全独立（不再跟随全局主题）：
    // 由 MusicThemePrefs（独立 music_theme prefs）驱动，用户切主题才变。
    // 之前 SideEffect 强制跟全局 LocalThemeStyle 会把音乐页导航覆盖成全局样式
    // （全局 native → 音乐导航变白色通栏 NavigationBar，即"白色图块"的根源）。
    val context = LocalContext.current
    // R109：没有可用音源时，进入音乐模块弹一次「云端获取音源」提醒（「稍后」后 3 天内不再自动弹）。
    var showSourcePrompt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 音乐页进入即后台预热当前 LX 脚本，首播无需等待 QuickJS 初始化。
        LxRuntime.warmup(context)
        if (MusicSourceStore.activeSources(context).isEmpty() && !MusicSourcePromptPrefs.isSnoozed(context)) {
            showSourcePrompt = true
        }
    }
    // 用 rememberSaveable：navigate 进播放器/详情页时 MusicHomeScreen 离开组合，返回时能恢复原 tab（不再跳回发现）
    var selectedTabName by rememberSaveable { mutableStateOf(MusicNavTab.DISCOVER.name) }
    var showEcosystem by remember { mutableStateOf(false) }
    // SaveableStateHolder：切 tab 时保留各 tab 的 rememberSaveable 状态（下载弹窗目标/滚动位置等不丢）
    val tabStateHolder = rememberSaveableStateHolder()

    // 读取 selectedTabName 会订阅状态，重组时自动更新
    val selectedTab = MusicNavTab.valueOf(selectedTabName)
    val mediaState by container.media.state.collectAsStateWithLifecycle()
    val hasMiniPlayer = mediaState.uri != null
    // R82：音乐模块内的悬浮球。收起后隐藏底部迷你条，改为右下角可拖动圆球；点击展开紧凑控制面板。
    var musicFloatingBall by rememberSaveable { mutableStateOf(false) }
    var musicFloatingExpanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hasMiniPlayer) {
        if (!hasMiniPlayer) {
            musicFloatingBall = false
            musicFloatingExpanded = false
        }
    }
    val requestNext: () -> Unit = {
        if (!MusicOnlineQueueCoordinator.requestNext(context, container.media)) {
            container.media.skipToNext()
        }
    }

    fun switchTab(tab: MusicNavTab) {
        if (tab.name == selectedTabName) return
        selectedTabName = tab.name
    }

    // 返回键行为：悬浮球展开时先收回控制面板，悬浮球模式下先恢复迷你条；
    // 在歌单/本地/收藏/我的子标签时先回「发现」，默认发现页才离开音乐模块。
    BackHandler(enabled = true) {
        when {
            musicFloatingBall && musicFloatingExpanded -> musicFloatingExpanded = false
            musicFloatingBall -> musicFloatingBall = false
            selectedTab != MusicNavTab.DISCOVER -> selectedTabName = MusicNavTab.DISCOVER.name
            else -> navController.popBackStack()
        }
    }

    val ambientPalette = remember(mediaState.uri?.toString(), mediaState.coverUrl, MusicThemeState.style) {
        if (MusicThemeState.isVoyage()) {
            MusicVoyage.Clay to MusicVoyage.Amber
        } else {
            musicAccentPalette(mediaState.coverUrl.ifBlank { mediaState.uri?.toString().orEmpty() })
        }
    }

    // Round14 真磨砂背景：原生主题或 API<31 提供 null，三个悬浮件自动退回半透明渐变
    val backdrop: MusicBackdrop? = when {
        MusicThemeState.isNative() || !backdropCompatible() -> null
        else -> rememberMusicBackdrop()
    }

    CompositionLocalProvider(LocalMusicBackdrop provides backdrop) {
    // R62：主屏动效开关提到外层，迷你播放器入场/退场也遵循「减少动态效果」。
    val homeMotionEnabled = LocalMotionEnabled.current
    val homeMotionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
    // A 方案：音乐模块独立配色——用音乐自己的 ColorScheme 包裹全部音乐内容，
    // 让所有 colorScheme.primary/tertiary/... 跟随音乐配色，而不是全局主题
    val musicDark = LocalThemeDark.current
    MusicThemeScope {
    MusicAmbientBackdrop(accent = ambientPalette) {
        Box(Modifier.fillMaxSize()) {
            // 内容区（顶部预留统一顶栏空间；底部不留 padding，让列表内容一直延伸到屏幕底部，
            // 在 MiniPlayer 与导航栏之间的缝隙、以及浮层后面都能透出页面内容）
            val contentBottomPad by animateDpAsState(
                targetValue = 0.dp,
                animationSpec = tween(durationMillis = 220),
                label = "contentBottomPad"
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = contentBottomPad)
                    .musicBackdropSource(backdrop)
            ) {
                    // 【用户反馈】顶部不留 padding，让列表内容延伸到屏幕顶部，
                    // 顶部胶囊悬浮区域（statusBar + 8dp + 58dp）缝隙透出页面内容（与底部对称）
                    Spacer(Modifier.height(0.dp))
                    val motionEnabled = LocalMotionEnabled.current
                    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (!motionEnabled) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val enterMs = (250 * motionScale).toInt().coerceAtLeast(120)
                                val exitMs = (170 * motionScale).toInt().coerceAtLeast(100)
                                (slideInHorizontally(
                                    initialOffsetX = { width -> if (forward) width / 14 else -width / 14 },
                                    animationSpec = tween(enterMs, easing = FastOutSlowInEasing)
                                ) + fadeIn(tween(enterMs)) + scaleIn(initialScale = 0.992f, animationSpec = tween(enterMs))) togetherWith
                                    (slideOutHorizontally(
                                        targetOffsetX = { width -> if (forward) -width / 20 else width / 20 },
                                        animationSpec = tween(exitMs, easing = FastOutSlowInEasing)
                                    ) + fadeOut(tween(exitMs)) + scaleOut(targetScale = 0.996f, animationSpec = tween(exitMs)))
                            }
                        },
                        label = "music_tab_content_transition",
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    ) { tab ->
                        when (tab) {
                            MusicNavTab.DISCOVER -> tabStateHolder.SaveableStateProvider(tab.name) {
                                MusicDiscoverScreen(navController = navController)
                            }
                            MusicNavTab.PLAYLIST -> tabStateHolder.SaveableStateProvider(tab.name) {
                                PlaylistListScreen(navController, showTopBar = false)
                            }
                            MusicNavTab.LOCAL -> tabStateHolder.SaveableStateProvider(tab.name) {
                                MusicLibraryScreen(navController, showNavBar = false)
                            }
                            MusicNavTab.CLOUD -> tabStateHolder.SaveableStateProvider(tab.name) {
                                MusicCloudScreen(navController, container)
                            }
                            MusicNavTab.MINE -> tabStateHolder.SaveableStateProvider(tab.name) {
                                MusicMineScreen(
                                    navController = navController,
                                    container = container,
                                    onOpenEcosystem = { showEcosystem = true },
                                    onOpenFavorites = { switchTab(MusicNavTab.CLOUD) },
                                    onOpenLocal = { switchTab(MusicNavTab.LOCAL) },
                                )
                            }
                        }
                    }
                }

                // 顶部统一液态玻璃悬浮导航栏（覆盖在内容之上，居中）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MusicTopBar(
                        tab = selectedTab,
                        onOpenEcosystem = { showEcosystem = true },
                        onOpenRecognize = {
                            navController.navigateTyped(QfTypedRoute.MusicRecognize) { launchSingleTop = true }
                        },
                        playing = mediaState.isPlaying,
                    )
                }

                // Mini Player：始终位于音乐导航胶囊上方，不遮挡列表最后一项。bottom=96dp 保证与底部导航胶囊有明确空隙
                AnimatedVisibility(
                    visible = hasMiniPlayer && !musicFloatingBall,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = if (homeMotionEnabled) {
                        val enterMs = (320 * homeMotionScale).toInt().coerceAtLeast(120)
                        slideInVertically(
                            initialOffsetY = { it / 2 },
                            animationSpec = tween(durationMillis = enterMs, easing = FastOutSlowInEasing)
                        ) + fadeIn(animationSpec = tween(enterMs))
                    } else EnterTransition.None,
                    exit = if (homeMotionEnabled) {
                        val exitMs = (240 * homeMotionScale).toInt().coerceAtLeast(100)
                        slideOutVertically(
                            targetOffsetY = { it / 2 },
                            animationSpec = tween(durationMillis = exitMs, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(exitMs))
                    } else ExitTransition.None,
                ) {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        MediaMiniPlayer(
                            media = container.media.player,
                            stateFlow = container.media.state,
                            navController = navController,
                            visible = true,
                            onToggle = { container.media.toggle() },
                            onNext = requestNext,
                            onPrevious = { container.media.skipToPrevious() },
                            onClose = { container.media.stop() },
                            onCollapseToBall = {
                                musicFloatingExpanded = false
                                musicFloatingBall = true
                            },
                        )
                    }
                }

                // R82 音乐悬浮球：底部迷你条收起后显示；点击圆形球展开控制面板。
                AnimatedVisibility(
                    visible = hasMiniPlayer && musicFloatingBall,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 100.dp),
                    enter = if (homeMotionEnabled) {
                        val enterMs = (240 * homeMotionScale).toInt().coerceAtLeast(100)
                        (fadeIn(tween(enterMs)) + scaleIn(initialScale = 0.84f, animationSpec = tween(enterMs)))
                    } else EnterTransition.None,
                    exit = if (homeMotionEnabled) {
                        val exitMs = (160 * homeMotionScale).toInt().coerceAtLeast(80)
                        (fadeOut(tween(exitMs)) + scaleOut(targetScale = 0.84f, animationSpec = tween(exitMs)))
                    } else ExitTransition.None,
                ) {
                    MusicFloatingBall(
                        state = mediaState,
                        expanded = musicFloatingExpanded,
                        onExpandedChange = { musicFloatingExpanded = it },
                        onToggle = { container.media.toggle() },
                        onNext = requestNext,
                        onOpen = {
                            mediaState.uri?.let { uri ->
                                navController.navigate(MediaPlayerRoute.create(uri)) { launchSingleTop = true }
                            }
                        },
                        onClose = {
                            container.media.stop()
                            musicFloatingBall = false
                            musicFloatingExpanded = false
                        },
                    )
                }

                // 底部悬浮 5-tab 导航（覆盖在内容之上，居中；原生风格通栏贴近底部，无 16dp 空隙）
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (MusicThemeState.isNative()) 0.dp else 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MusicNavBar(
                        selected = selectedTab,
                        onSelect = { switchTab(it) },
                    )
                }
            }
    }
    }
    }

    if (showEcosystem) {
        MusicEcosystemSheet(
            onDismiss = { showEcosystem = false },
            onSourcesChanged = {},
        )
    }

    if (showSourcePrompt) {
        MusicSourcePromptDialog(
            onDismiss = { showSourcePrompt = false },
            onImported = { showSourcePrompt = false },
        )
    }
}
