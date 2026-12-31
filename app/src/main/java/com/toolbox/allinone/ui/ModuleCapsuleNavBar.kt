package com.toolbox.allinone.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared capsule geometry only. Each module supplies its own palette; no module theme/state is read here. */
data class ModuleCapsuleNavItem(val key: String, val label: String, val icon: ImageVector)

@Composable
fun ModuleCapsuleNavBar(
    items: List<ModuleCapsuleNavItem>, selectedKey: String, onSelect: (String) -> Unit,
    accent: Color, surface: Color, selectedContent: Color, content: Color,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.widthIn(max = 360.dp).fillMaxWidth().height(58.dp)
        .shadow(5.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .14f), spotColor = Color.Black.copy(alpha = .18f))
        .clip(shape).background(surface.copy(alpha = .94f))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / items.size
            val index = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
            val offset by animateDpAsState(tabWidth * index, spring(dampingRatio = .82f, stiffness = 320f), label = "moduleCapsuleOffset")
            Box(Modifier.offset(x = offset + 5.dp).width(tabWidth - 10.dp).fillMaxHeight().padding(vertical = 5.dp).clip(RoundedCornerShape(24.dp)).background(accent.copy(alpha = .18f)))
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Start) {
                items.forEach { item ->
                    val active = item.key == selectedKey
                    Column(Modifier.width(tabWidth).fillMaxHeight().clickable(interactionSource = remember(item.key) { MutableInteractionSource() }, indication = null) { onSelect(item.key) }.semantics { selected = active }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(item.icon, contentDescription = item.label, tint = if (active) accent else content.copy(alpha = .82f), modifier = Modifier.size(20.dp))
                        Text(item.label, color = if (active) selectedContent else content.copy(alpha = .82f), fontSize = 10.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }
        }
    }
}
