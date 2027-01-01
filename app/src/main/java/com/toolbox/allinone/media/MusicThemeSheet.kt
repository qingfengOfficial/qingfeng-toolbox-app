package com.toolbox.allinone.media
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.ThemePresets
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.parseHexColor
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider

/**
 * 音乐模块主题切换面板：只影响音乐模块自身，绝不写全局主题 prefs。
 * 音乐风格（暖纸/原生/液态玻璃/iOS）写独立 MusicThemePrefs（music_theme），
 * 不触碰 ThemeKeys.STYLE / NAV_STYLE —— 否则全局重组 + 主界面导航联动会干扰主界面。
 */
@Composable
fun MusicThemeSheet(onDismiss: () -> Unit) {
    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
        MochiMaterialTheme(useMochiControls = true) { MusicThemeSheetContent(onDismiss) }
    }
}

@Composable
private fun MusicThemeSheetContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // 音乐主题独立存储（music_theme prefs），与全局主题隔离
    var musicStyle by remember { mutableStateOf(MusicThemeState.style) }
    var colorSource by remember { mutableStateOf(MusicThemeState.colorSource) }
    var accent by remember { mutableStateOf(MusicThemeState.accent) }
    var customHex by remember { mutableStateOf(MusicThemeState.customHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = musicDialogShape(),
        containerColor = musicSheetCardColor(),
        title = { Text("音乐主题", fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily()) },
        text = {
            // 弹窗走独立 Window，不继承 MusicHomeScreen 的嵌套 MaterialTheme——
            // 必须在这里单独包音乐配色，否则弹窗内配色仍是全局主题（架构评审 P0-2）
            MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Text("音乐配色", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ThemePresets.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            val selected = colorSource == "preset" && accent == preset.id
                            OutlinedButton(
                                onClick = {
                                    // 点选即生效：直接写状态 + 持久化
                                    colorSource = "preset"; accent = preset.id
                                    MusicThemeState.setColor("preset", preset.id, customHex)
                                    MusicThemePrefs.setColor(context, "preset", preset.id, customHex)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(Modifier.size(16.dp).background(preset.color, CircleShape))
                                Spacer(Modifier.width(4.dp))
                                Text(preset.name, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiTextField(
                        value = customHex,
                        onValueChange = {
                            customHex = it; colorSource = "custom"
                            // 输入即生效（合法时立即应用）
                            if (parseHexColor(it) != null) {
                                MusicThemeState.setColor("custom", accent, it)
                                MusicThemePrefs.setColor(context, "custom", accent, it)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = "自定义 HEX",
                        singleLine = true,
                        error = if (parseHexColor(customHex) == null) "HEX 格式无效" else null,
                    )
                    MochiChip(
                        label = "系统动态",
                        selected = colorSource == "dynamic",
                        onClick = {
                            // 点选即生效
                            colorSource = "dynamic"
                            MusicThemeState.setColor("dynamic", accent, customHex)
                            MusicThemePrefs.setColor(context, "dynamic", accent, customHex)
                        },
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))

                Text("音乐模块主题样式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        MusicThemePrefs.STYLE_VOYAGE to "暖纸",
                        "native" to "原生",
                        "glass" to "液态玻璃",
                        "ios" to "iOS",
                    ).forEach { (id, label) ->
                        MochiChip(
                            label = label,
                            selected = musicStyle == id,
                            onClick = {
                                // 点选即生效：直接写状态 + 持久化，不等"应用"按钮
                                musicStyle = id
                                MusicThemeState.set(id)
                                MusicThemePrefs.setStyle(context, id)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    when (musicStyle) {
                        // R125：与全局主题说明一致——液态玻璃=中性玻璃浮层+实色分组卡+28dp 连续圆角
                        "glass" -> "浮层毛玻璃 · 实色分组卡 · 28dp 连续圆角"
                        // R125：iOS=分组列表+系统色板+26dp 连续圆角
                        "ios" -> "分组列表 · 系统色板 · 26dp 连续圆角"
                        else -> "暖纸：米纸底、陶土红与衬线标题；切到该样式时固定使用暖色，不再套用上面的自定义配色。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                }
                } // 关 MaterialTheme（弹窗音乐配色包裹）
        },
        confirmButton = {
            // 所有选项点选即生效（直接写 MusicThemeState + prefs），按钮只负责关闭
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}