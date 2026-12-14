package com.toolbox.allinone.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalQfHazeState
import com.toolbox.allinone.ui.theme.LocalThemeDark
import dev.chrisbanes.haze.hazeChild

/** Module-owned tab model: visual structure is shared, colors always come from the active feature theme. */
data class FeatureLiquidGlassNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Floating liquid-glass capsule for feature workspaces (reader/video).
 * It intentionally does not read MusicThemeState or the global navigation style,
 * so the shared geometry cannot couple feature palettes or settings.
 */
@Composable
fun FeatureLiquidGlassCapsuleNav(
    items: List<FeatureLiquidGlassNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val dark = LocalThemeDark.current
    val scheme = MaterialTheme.colorScheme
    val hazeState = LocalQfHazeState.current
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val capsuleWidth = (screenWidth - 28).coerceIn(260, 420).dp
    val capsuleHeight = 64.dp
    val shape = RoundedCornerShape(32.dp)
    val inset = 6.dp
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val selectedOffset by animateDpAsState(
        targetValue = (capsuleWidth / items.size) * selectedIndex,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "featureLiquidGlassNavOffset",
    )

    val glassBrush = if (dark) {
        Brush.verticalGradient(
            listOf(
                scheme.surface.copy(alpha = 0.90f),
                scheme.surfaceVariant.copy(alpha = 0.78f),
                scheme.background.copy(alpha = 0.91f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.88f),
                scheme.surface.copy(alpha = 0.78f),
                scheme.surfaceVariant.copy(alpha = 0.70f),
            ),
        )
    }
    val outlineBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.24f else 0.78f),
            scheme.outlineVariant.copy(alpha = if (dark) 0.48f else 0.42f),
            Color.White.copy(alpha = if (dark) 0.08f else 0.48f),
        ),
    )
    val selectionBrush = Brush.verticalGradient(
        listOf(
            scheme.primary.copy(alpha = if (dark) 0.36f else 0.16f),
            scheme.primaryContainer.copy(alpha = if (dark) 0.82f else 0.94f),
        ),
    )

    Box(
        modifier = modifier
            .width(capsuleWidth)
            .height(capsuleHeight)
            .shadow(
                elevation = if (dark) 12.dp else 9.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.30f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.32f else 0.17f),
            )
            .clip(shape)
            .then(if (hazeState != null) Modifier.hazeChild(state = hazeState, shape = shape) else Modifier)
            .background(glassBrush)
            .border(1.dp, outlineBrush, shape),
    ) {
        // Soft refraction highlight. It is clipped to the capsule so no square plate
        // can appear around the floating bar on light or dark themes.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.12f else 0.52f),
                            scheme.primary.copy(alpha = if (dark) 0.08f else 0.035f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / items.size
            Box(
                modifier = Modifier
                    .offset(x = selectedOffset + inset)
                    .width(tabWidth - inset * 2)
                    .fillMaxHeight()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(selectionBrush)
                    .border(
                        width = 0.7.dp,
                        color = Color.White.copy(alpha = if (dark) 0.13f else 0.56f),
                        shape = RoundedCornerShape(25.dp),
                    ),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Start) {
                items.forEach { item ->
                    val active = item.key == selectedKey
                    val tint = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant.copy(alpha = 0.92f)
                    Column(
                        modifier = Modifier
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember(item.key) { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(item.key) }
                            .semantics { selected = active },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
