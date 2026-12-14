package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Central width/column rules so every feature adapts consistently on phones/tablets. */
@Composable
fun qfAdaptiveColumns(minColumnWidthDp: Int = 340): Int {
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        width >= 1000 -> 3
        width >= minColumnWidthDp * 2 + 32 -> 2
        else -> 1
    }
}

@Composable
fun QfContentFrame(
    modifier: Modifier = Modifier,
    maxWidth: Int = 920,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = maxWidth.dp),
        content = content
    )
}

