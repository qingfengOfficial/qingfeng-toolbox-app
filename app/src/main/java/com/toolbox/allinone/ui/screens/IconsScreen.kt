package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

data class IconEntry(val name: String, val icon: ImageVector, val category: String)

val materialIcons = listOf(
    // 操作
    IconEntry("Add", Icons.Default.Add, "操作"),
    IconEntry("Close", Icons.Default.Close, "操作"),
    IconEntry("Check", Icons.Default.Check, "操作"),
    IconEntry("Search", Icons.Default.Search, "操作"),
    IconEntry("Delete", Icons.Default.Delete, "操作"),
    IconEntry("Edit", Icons.Default.Edit, "操作"),
    IconEntry("Share", Icons.Default.Share, "操作"),
    IconEntry("Copy", Icons.Default.ContentCopy, "操作"),
    IconEntry("Paste", Icons.Default.ContentPaste, "操作"),
    IconEntry("Download", Icons.Default.Download, "操作"),
    IconEntry("Upload", Icons.Default.Upload, "操作"),
    IconEntry("Refresh", Icons.Default.Refresh, "操作"),
    IconEntry("Undo", Icons.Default.Undo, "操作"),
    IconEntry("Redo", Icons.Default.Redo, "操作"),
    // 导航
    IconEntry("ArrowBack", Icons.Default.ArrowBack, "导航"),
    IconEntry("ArrowForward", Icons.Default.ArrowForward, "导航"),
    IconEntry("Menu", Icons.Default.Menu, "导航"),
    IconEntry("Home", Icons.Default.Home, "导航"),
    IconEntry("Settings", Icons.Default.Settings, "导航"),
    IconEntry("MoreVert", Icons.Default.MoreVert, "导航"),
    IconEntry("ExpandMore", Icons.Default.ExpandMore, "导航"),
    IconEntry("ChevronRight", Icons.Default.ChevronRight, "导航"),
    // 通信
    IconEntry("Email", Icons.Default.Email, "通信"),
    IconEntry("Phone", Icons.Default.Phone, "通信"),
    IconEntry("Chat", Icons.Default.Chat, "通信"),
    IconEntry("Notifications", Icons.Default.Notifications, "通信"),
    IconEntry("Send", Icons.Default.Send, "通信"),
    IconEntry("Call", Icons.Default.Call, "通信"),
    // 媒体
    IconEntry("PlayArrow", Icons.Default.PlayArrow, "媒体"),
    IconEntry("Pause", Icons.Default.Pause, "媒体"),
    IconEntry("Stop", Icons.Default.Stop, "媒体"),
    IconEntry("SkipNext", Icons.Default.SkipNext, "媒体"),
    IconEntry("SkipPrevious", Icons.Default.SkipPrevious, "媒体"),
    IconEntry("VolumeUp", Icons.Default.VolumeUp, "媒体"),
    IconEntry("VolumeOff", Icons.Default.VolumeOff, "媒体"),
    IconEntry("Mic", Icons.Default.Mic, "媒体"),
    IconEntry("CameraAlt", Icons.Default.CameraAlt, "媒体"),
    IconEntry("Photo", Icons.Default.Photo, "媒体"),
    IconEntry("Videocam", Icons.Default.Videocam, "媒体"),
    IconEntry("MusicNote", Icons.Default.MusicNote, "媒体"),
    // 文件
    IconEntry("Folder", Icons.Default.Folder, "文件"),
    IconEntry("File", Icons.Default.InsertDriveFile, "文件"),
    IconEntry("Description", Icons.Default.Description, "文件"),
    IconEntry("Cloud", Icons.Default.Cloud, "文件"),
    IconEntry("AttachFile", Icons.Default.AttachFile, "文件"),
    IconEntry("Link", Icons.Default.Link, "文件"),
    IconEntry("Print", Icons.Default.Print, "文件"),
    // 状态
    IconEntry("Favorite", Icons.Default.Favorite, "状态"),
    IconEntry("Star", Icons.Default.Star, "状态"),
    IconEntry("Bookmark", Icons.Default.Bookmark, "状态"),
    IconEntry("ThumbUp", Icons.Default.ThumbUp, "状态"),
    IconEntry("Visibility", Icons.Default.Visibility, "状态"),
    IconEntry("VisibilityOff", Icons.Default.VisibilityOff, "状态"),
    IconEntry("Lock", Icons.Default.Lock, "状态"),
    IconEntry("LockOpen", Icons.Default.LockOpen, "状态"),
    // 设备
    IconEntry("Phone Android", Icons.Default.PhoneAndroid, "设备"),
    IconEntry("Computer", Icons.Default.Computer, "设备"),
    IconEntry("Watch", Icons.Default.Watch, "设备"),
    IconEntry("Tv", Icons.Default.Tv, "设备"),
    IconEntry("Headphones", Icons.Default.Headphones, "设备"),
    IconEntry("Bluetooth", Icons.Default.Bluetooth, "设备"),
    IconEntry("Wifi", Icons.Default.Wifi, "设备"),
    IconEntry("Battery", Icons.Default.BatteryFull, "设备"),
    // 天气
    IconEntry("WbSunny", Icons.Default.WbSunny, "天气"),
    IconEntry("Cloud", Icons.Default.Cloud, "天气"),
    IconEntry("Water", Icons.Default.Water, "天气"),
    IconEntry("Air", Icons.Default.Air, "天气"),
    IconEntry("Thunderstorm", Icons.Default.Thunderstorm, "天气"),
    // 人物
    IconEntry("Person", Icons.Default.Person, "人物"),
    IconEntry("Group", Icons.Default.Group, "人物"),
    IconEntry("AccountCircle", Icons.Default.AccountCircle, "人物"),
    // 其他
    IconEntry("Calendar", Icons.Default.CalendarMonth, "其他"),
    IconEntry("Clock", Icons.Default.AccessTime, "其他"),
    IconEntry("LocationOn", Icons.Default.LocationOn, "其他"),
    IconEntry("Map", Icons.Default.Map, "其他"),
    IconEntry("Flag", Icons.Default.Flag, "其他"),
    IconEntry("Language", Icons.Default.Language, "其他"),
    IconEntry("Public", Icons.Default.Public, "其他"),
    IconEntry("Info", Icons.Default.Info, "其他"),
    IconEntry("Warning", Icons.Default.Warning, "其他"),
    IconEntry("Error", Icons.Default.Error, "其他"),
    IconEntry("Help", Icons.Default.Help, "其他"),
    IconEntry("Lightbulb", Icons.Default.Lightbulb, "其他"),
    IconEntry("Palette", Icons.Default.Palette, "其他"),
    IconEntry("Brush", Icons.Default.Brush, "其他"),
    IconEntry("Code", Icons.Default.Code, "其他"),
    IconEntry("Bug", Icons.Default.BugReport, "其他"),
    IconEntry("Build", Icons.Default.Build, "其他"),
    IconEntry("Calculate", Icons.Default.Calculate, "其他"),
    IconEntry("QrCode", Icons.Default.QrCode, "其他"),
    IconEntry("Casino", Icons.Default.Casino, "其他"),
    IconEntry("Eco", Icons.Default.Eco, "其他"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconsScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf<IconEntry?>(null) }
    val categories = remember { materialIcons.map { it.category }.distinct() }

    val filtered = remember(query) {
        if (query.isBlank()) materialIcons
        else materialIcons.filter { it.name.contains(query, true) || it.category.contains(query, true) }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("图标库") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            // 搜索
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("搜索图标") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "清除") }
                }
            )

            Spacer(Modifier.height(8.dp))
            Text("${filtered.size} 个图标", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            // 图标网格
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.name }) { entry ->
                    ElevatedCard(
                        modifier = Modifier.aspectRatio(1f).clickable { selectedIcon = entry },
                        colors = if (selectedIcon == entry) CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                 else CardDefaults.elevatedCardColors()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(entry.icon, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text(entry.name, fontSize = 7.sp, textAlign = TextAlign.Center, maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 选中图标详情
            selectedIcon?.let { icon ->
                ElevatedCard(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon.icon, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(icon.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("分类: ${icon.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Icons.Default.${icon.name.replace(" ", "")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}
