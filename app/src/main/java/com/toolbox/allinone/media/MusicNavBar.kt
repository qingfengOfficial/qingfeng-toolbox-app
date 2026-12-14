package com.toolbox.allinone.media

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic

/** Music area tabs. */
enum class MusicNavTab(val label: String, val icon: ImageVector) {
    DISCOVER("发现", Icons.Default.GraphicEq),
    PLAYLIST("歌单", Icons.Default.QueueMusic),
    LOCAL("本地", Icons.Default.Headphones),
    CLOUD("收藏", Icons.Default.Favorite),
    MINE("我的", Icons.Default.Person),
}

/** Music nav is now a thin adapter over the shared capsule implementation used by Reader too. */
@Composable
fun MusicNavBar(
    selected: MusicNavTab,
    onSelect: (MusicNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    MusicStyledNavBar(
        items = MusicNavTab.entries.map { tab -> MusicStyledNavItem(tab.name, tab.label, tab.icon) },
        selectedKey = selected.name,
        onSelect = { key -> MusicNavTab.entries.firstOrNull { it.name == key }?.let(onSelect) },
        modifier = if (MusicThemeState.isNative()) modifier.fillMaxWidth() else modifier,
    )
}
