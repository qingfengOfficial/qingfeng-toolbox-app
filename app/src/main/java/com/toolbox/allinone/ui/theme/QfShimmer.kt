@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer

/**
 * 骨架屏微光层：引入 Compose Shimmer，为列表/详情加载态提供与真实布局同形的占位。
 * 关闭应用动效时自动退回静态占位块，不持续刷新画面。
 */

@Composable
fun QfShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
    shimmer: Shimmer? = null,
) {
    val motionEnabled = LocalMotionEnabled.current
    val localShimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    val activeShimmer = shimmer ?: localShimmer
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .then(if (motionEnabled) Modifier.shimmer(activeShimmer) else Modifier)
    )
}

/**
 * 通用列表骨架屏：头像/图标占位 + 两到三行文字占位 + 尾部短占位，
 * 用于统计、聚合搜索、应用列表、数据中心等需要读盘的加载阶段，避免整页转圈造成布局跳动。
 */
@Composable
fun QfSkeletonList(
    modifier: Modifier = Modifier,
    count: Int = 3,
    rows: Int = 2,
    showAvatar: Boolean = true,
) {
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count.coerceAtLeast(1)) { index ->
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showAvatar) {
                        QfShimmerPlaceholder(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            shimmer = shimmer,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QfShimmerPlaceholder(
                            modifier = Modifier.fillMaxWidth(if (index % 2 == 0) 0.62f else 0.48f).height(13.dp),
                            shimmer = shimmer,
                        )
                        repeat((rows - 1).coerceAtLeast(0)) { line ->
                            QfShimmerPlaceholder(
                                modifier = Modifier.fillMaxWidth(if (line % 2 == 0) 0.86f else 0.70f).height(10.dp),
                                shimmer = shimmer,
                            )
                        }
                    }
                    QfShimmerPlaceholder(
                        modifier = Modifier.width(34.dp).height(12.dp),
                        shimmer = shimmer,
                    )
                }
            }
        }
    }
}
