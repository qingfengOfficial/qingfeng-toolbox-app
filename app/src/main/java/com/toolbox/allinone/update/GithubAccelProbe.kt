package com.toolbox.allinone.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** 探活弹窗的状态：先把所有候选线路以「探测中」列出来，再逐条回填延迟并自动选中最低延迟线路。 */
data class GithubAccelProbeState(
    val title: String,
    val subtitle: String,
    val routes: List<AccelRoute>,
    val probing: Boolean,
    val selectedUrl: String? = null,
    val actionHint: String = "即将开始下载；如需中止请点右侧「取消」。",
)

/** 探活流程被程序主动中断（宿主页面销毁或用户点弹窗内「取消」）时抛出。 */
class GithubAccelProbeCancelledException : RuntimeException("已取消加速线路探测")

/**
 * 全局 GitHub 加速探活弹窗协调器。
 *
 * 软件更新与云端音源下载都调用 [probeWithDialog]：弹窗显示每条加速地址的真实延迟，
 * 自动高亮最低延迟线路，停留约 1.5 秒后自动关闭并返回排序后的线路开始下载。
 * 探测期间弹窗不可点击外部或返回键关闭，避免用户误触把正在进行的下载准备流程终止。
 */
object GithubAccelProbeHub {
    private val _state = MutableStateFlow<GithubAccelProbeState?>(null)
    val state: StateFlow<GithubAccelProbeState?> = _state.asStateFlow()
    @Volatile private var activeCancel: CompletableDeferred<Unit>? = null

    /** 宿主销毁或弹窗内「取消」按钮调用；点空白/返回键不会触发。 */
    fun cancel() {
        activeCancel?.complete(Unit)
        _state.value = null
    }

    suspend fun probeWithDialog(
        rawUrl: String,
        title: String,
        subtitle: String,
        force: Boolean = true,
        holdMs: Long = 1600L,
        actionHint: String = "即将开始下载；如需中止请点右侧「取消」。",
    ): List<AccelRoute> {
        if (rawUrl.isBlank()) return emptyList()
        val pending = GithubAccel.candidates(rawUrl)
        val cancelSignal = CompletableDeferred<Unit>()
        activeCancel = cancelSignal
        try {
            _state.value = GithubAccelProbeState(
                title = title,
                subtitle = subtitle,
                routes = pending.map { it.copy(probed = false, latencyMs = -1L, failure = null) },
                probing = true,
                actionHint = actionHint,
            )
            val ranked = try {
                // 探活放在独立作用域：用户点击取消后立即返回，不等待阻塞中的 HTTP 探活线程收尾。
                // 旧实现用 coroutineScope 结构化等待，取消后还要等所有线路探测结束，弹窗看起来“点不动”。
                val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val task = probeScope.async { GithubAccel.rank(rawUrl, force = force) }
                try {
                    while (!task.isCompleted) {
                        if (cancelSignal.isCompleted) {
                            _state.value = null
                            throw GithubAccelProbeCancelledException()
                        }
                        withTimeoutOrNull(40L) { cancelSignal.await() }
                    }
                    if (cancelSignal.isCompleted) {
                        _state.value = null
                        throw GithubAccelProbeCancelledException()
                    }
                    try {
                        task.await()
                    } catch (error: CancellationException) {
                        _state.value = null
                        throw error
                    } catch (error: Exception) {
                        pending.map { it.copy(probed = true, failure = error.message ?: error.javaClass.simpleName) }
                    }
                } finally {
                    probeScope.cancel()
                }
            } catch (cancelled: CancellationException) {
                _state.value = null
                throw cancelled
            }
            if (cancelSignal.isCompleted) {
                _state.value = null
                throw GithubAccelProbeCancelledException()
            }
            val best = ranked.firstOrNull { it.usable }
            _state.value = GithubAccelProbeState(
                title = title,
                subtitle = subtitle,
                routes = ranked,
                probing = false,
                selectedUrl = best?.url,
                actionHint = actionHint,
            )
            val cancelledDuringHold = withTimeoutOrNull(holdMs) { cancelSignal.await() } != null
            _state.value = null
            if (cancelledDuringHold) throw GithubAccelProbeCancelledException()
            return ranked
        } finally {
            if (activeCancel === cancelSignal) activeCancel = null
        }
    }
}

/** 挂在主界面根节点一次；任何页面调用 [GithubAccelProbeHub.probeWithDialog] 都会弹出它。 */
@Composable
fun GithubAccelProbeHost() {
    val state by GithubAccelProbeHub.state.collectAsState()
    val current = state ?: return
    val best = current.routes.firstOrNull { it.usable && it.url == current.selectedUrl }
    val scrimInteraction = remember { MutableInteractionSource() }
    Dialog(
        // 探测期间不允许点外部/返回键关闭；只有弹窗内明确的「取消」按钮才能中止，避免误触打断下载准备。
        // 主界面是 edge-to-edge 沉浸式，弹窗必须同时关闭 decorFitsSystemWindows 才能铺满整屏并拦住系统栏区域的触摸；
        // 否则点屏幕空白/状态栏/导航栏会落到下层更新弹窗，把更新流程一起关掉并取消协程。
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = {},
                )
                .systemBarsPadding()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).heightIn(max = 560.dp),
                shape = QfPopupDefaults.dialogShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                if (current.probing) Icons.Default.CloudDownload else Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(9.dp).size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                current.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                current.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // 线路多（15 条加速 + 官方直连）时必须限高内部滚动，否则弹窗会顶出屏幕把底部按钮挤没。
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        current.routes.forEach { route ->
                            val isBest = !current.probing && route.url == current.selectedUrl
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isBest) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (current.probing && !route.probed) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            if (isBest) Icons.Default.CheckCircle else Icons.Default.Bolt,
                                            contentDescription = null,
                                            tint = when {
                                                isBest -> MaterialTheme.colorScheme.primary
                                                route.usable -> MaterialTheme.colorScheme.onSurfaceVariant
                                                else -> MaterialTheme.colorScheme.error
                                            },
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            route.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isBest) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            if (route.accelerated) "加速线路" else "官方直连",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            current.probing && !route.probed -> "探测中…"
                                            route.usable -> "${route.latencyMs} ms" + if (isBest) " · 最快" else ""
                                            else -> route.failure ?: "不可用"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (route.usable) FontWeight.SemiBold else FontWeight.Normal,
                                        color = when {
                                            isBest -> MaterialTheme.colorScheme.primary
                                            route.usable -> MaterialTheme.colorScheme.onSurface
                                            else -> MaterialTheme.colorScheme.error
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 118.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (current.probing) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "正在探测 ${current.routes.size} 条线路…",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    "完成后自动选择最低延迟并继续；点空白处不会中断，如需中止请点右侧「取消」。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    if (best != null) {
                                        "已自动选择「${best.label} · ${best.latencyMs} ms」，即将开始…"
                                    } else {
                                        "所有线路均不可用，将按原始顺序尝试…"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (best != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    current.actionHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            onClick = { GithubAccelProbeHub.cancel() },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.height(44.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 15.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("取消", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
