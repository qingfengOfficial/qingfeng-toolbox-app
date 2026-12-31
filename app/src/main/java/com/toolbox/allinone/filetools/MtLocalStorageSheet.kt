package com.toolbox.allinone.filetools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * MT 管理器风格的「本地存储」底部面板：
 * 暗色标题区 + 存储占用进度条 + 本地文件夹（根目录/内部存储/公共目录） + 用户添加的本地文件夹 + 书签。
 * 全部为自研视觉与交互，不包含 MT 管理器源码或素材。
 */
@Composable
fun MtLocalStorageSheet(
    shortcuts: List<LocalFolderShortcut>,
    bookmarks: List<BrowserBookmark>,
    storageTotalBytes: Long,
    storageAvailableBytes: Long,
    activePaneLabel: String,
    onOpenPath: (String) -> Unit,
    onOpenBookmark: (BrowserBookmark) -> Unit,
    onRemoveBookmark: (BrowserBookmark) -> Unit,
    onAddCurrent: () -> Unit,
    onAddFolder: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = rememberMtPalette()
    val fraction = storageUsedFraction(storageTotalBytes, storageAvailableBytes).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth().background(p.paper)) {
        Column(Modifier.fillMaxWidth().background(p.topBar)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("本地", color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "本地存储",
                        color = p.onTopBar,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                    Text(
                        storageSummaryText(storageTotalBytes, storageAvailableBytes),
                        color = p.topBarSub,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "关闭本地存储", tint = p.onTopBar)
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.14f))) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(p.accent))
            }
        }

        MtSectionLabel("本地", trailing = "点击打开到${activePaneLabel}窗口")
        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                shortcuts.forEachIndexed { index, shortcut ->
                    if (index > 0) MtDivider(insetStart = 64.dp)
                    LocalShortcutRow(shortcut, onClick = { onOpenPath(shortcut.path) })
                }
            }
        }

        MtSectionLabel("已添加的文件夹", trailing = "${bookmarks.size} 个")
        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                if (bookmarks.isEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MtIconTile(Icons.Default.Folder, size = 42.dp, badgeText = "夹", badgeColor = MtColors.Grey)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("还没有添加本地文件夹", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "点下方「添加文件夹」选择常用目录，或用「添加当前目录」把正在浏览的文件夹固定到这里。",
                                color = p.muted,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                } else {
                    bookmarks.forEachIndexed { index, bookmark ->
                        if (index > 0) MtDivider(insetStart = 64.dp)
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenBookmark(bookmark) }.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MtIconTile(Icons.Default.Folder, size = 42.dp, badgeText = "夹", badgeColor = MtColors.Yellow)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    bookmark.name,
                                    color = p.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "已添加的本地文件夹 · 点击在${activePaneLabel}窗口打开",
                                    color = p.muted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            IconButton(onClick = { onRemoveBookmark(bookmark) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "移除 ${bookmark.name}",
                                    tint = p.muted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MtButton(
                "添加当前目录",
                onAddCurrent,
                filled = false,
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            )
            MtButton(
                "添加文件夹",
                onAddFolder,
                icon = Icons.Default.CreateNewFolder,
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            )
        }
        Text(
            "Android 11+ 直接浏览内部存储与根目录需要「所有文件访问」权限；未授权时可通过 SAF 选择并添加单个文件夹。仅访问你授权或系统允许的目录。",
            color = p.muted,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun LocalShortcutRow(shortcut: LocalFolderShortcut, onClick: () -> Unit) {
    val p = rememberMtPalette()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MtIconTile(localShortcutGlyph(shortcut.kind), size = 42.dp, badgeText = shortcut.badge, badgeColor = localShortcutColor(shortcut.kind))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(shortcut.title, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(shortcut.path, color = p.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        Surface(shape = RoundedCornerShape(3.dp), color = p.accentSoft) {
            Text(
                "打开",
                color = p.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}

private fun localShortcutGlyph(kind: LocalFolderKind): ImageVector = when (kind) {
    LocalFolderKind.ROOT -> Icons.Default.Storage
    LocalFolderKind.STORAGE -> Icons.Default.Folder
    LocalFolderKind.DOWNLOAD -> Icons.Default.Download
    LocalFolderKind.DOCUMENT -> Icons.Default.Description
    LocalFolderKind.DCIM -> Icons.Default.Image
    LocalFolderKind.PICTURE -> Icons.Default.Image
    LocalFolderKind.MUSIC -> Icons.Default.MusicNote
    LocalFolderKind.VIDEO -> Icons.Default.PlayCircle
}

private fun localShortcutColor(kind: LocalFolderKind): Color = when (kind) {
    LocalFolderKind.ROOT -> MtColors.Grey
    LocalFolderKind.STORAGE -> MtColors.Blue
    LocalFolderKind.DOWNLOAD -> MtColors.Green
    LocalFolderKind.DOCUMENT -> MtColors.Blue
    LocalFolderKind.DCIM -> MtColors.Purple
    LocalFolderKind.PICTURE -> MtColors.Orange
    LocalFolderKind.MUSIC -> MtColors.Red
    LocalFolderKind.VIDEO -> MtColors.Teal
}
