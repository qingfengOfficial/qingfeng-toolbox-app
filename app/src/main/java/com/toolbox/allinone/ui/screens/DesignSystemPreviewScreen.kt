package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfIosDatePickerCard
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfSlider
import com.toolbox.allinone.ui.theme.QfSuccessColor
import com.toolbox.allinone.ui.theme.QfWarningColor
import com.toolbox.allinone.ui.theme.QfErrorColor
import com.toolbox.allinone.ui.theme.QfSpacing
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import java.time.LocalDate

/**
 * A real, in-app component preview page for validating shared design tokens without
 * forcing the music, reader, and video modules into one visual style.
 */
@Composable
fun DesignSystemPreviewScreen(onBack: () -> Unit) {
    var demoSwitch by remember { mutableStateOf(true) }
    var demoText by remember { mutableStateOf("清风工具箱") }
    var feedback by remember { mutableStateOf("预览页的按钮会在这里反馈操作结果。") }
    val motionEnabled = LocalMotionEnabled.current

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("设计规范预览", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = QfSpacing.pageHorizontal,
                vertical = QfSpacing.pageVertical
            ),
            verticalArrangement = Arrangement.spacedBy(QfSpacing.cardGap)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(QfSpacing.xs)) {
                    Text("公共基础组件", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "统一基础色、间距、圆角与交互状态；音乐、阅读、视频仍可使用自己的模块配色。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(QfSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
                    ) {
                        Text("语义颜色", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs)) {
                            ColorToken("主色", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            ColorToken("次色", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            ColorToken("强调", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            ColorToken("容器", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs)) {
                            ColorToken("成功", QfSuccessColor, Modifier.weight(1f))
                            ColorToken("提醒", QfWarningColor, Modifier.weight(1f))
                            ColorToken("错误", QfErrorColor, Modifier.weight(1f))
                        }
                        Text(
                            "文字与图标优先使用 onSurface / onSurfaceVariant，避免深色模式下对比度不足。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(QfSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
                    ) {
                        Text("按钮与状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { feedback = "主要操作已触发"; demoText = "主要操作已触发" }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("主要操作")
                            }
                            OutlinedButton(onClick = { demoSwitch = !demoSwitch; feedback = "已切换示例开关" }) { Text("次要操作") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs)) {
                            AssistChip(onClick = { feedback = "组件状态：已就绪" }, label = { Text("已就绪") }, leadingIcon = { Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp)) })
                            AssistChip(onClick = { feedback = "组件状态：需要注意" }, label = { Text("需要注意") }, leadingIcon = { Icon(Icons.Default.Info, null, Modifier.size(16.dp)) })
                        }
                    }
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(QfSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
                    ) {
                        Text("输入框与设置项", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = demoText,
                            onValueChange = { demoText = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("示例输入") },
                            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) }
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("示例开关", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("验证触控、文本层级和控件间距", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = demoSwitch, onCheckedChange = { demoSwitch = it })
                        }
                    }
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(QfSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
                    ) {
                        Text("圆角与表面", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs)) {
                            Surface(
                                modifier = Modifier.weight(1f).height(72.dp),
                                shape = QfShape.small,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) { Box(contentAlignment = Alignment.Center) { Text("小圆角", color = MaterialTheme.colorScheme.onSecondaryContainer) } }
                            Surface(
                                modifier = Modifier.weight(1f).height(72.dp),
                                shape = QfShape.large,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) { Box(contentAlignment = Alignment.Center) { Text("标准卡片", color = MaterialTheme.colorScheme.onPrimaryContainer) } }
                            Surface(
                                modifier = Modifier.weight(1f).height(72.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) { Box(contentAlignment = Alignment.Center) { Text("圆形", color = MaterialTheme.colorScheme.onTertiaryContainer) } }
                        }
                    }
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(QfSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(QfSpacing.xs)
                    ) {
                        Text("动效状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (motionEnabled) "已启用：页面以轻量淡入与短距离滑动切换。" else "已关闭：页面直接切换，连续循环动效已停止。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { feedback = "文本操作已触发" }) { Text("这是一个普通文本操作") }
                        Text(feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text(
                    "提示：该页用于检查基础组件的整体观感。音乐、阅读和视频的专属主题应继续独立维护，不应直接套用同一套模块卡片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = QfSpacing.xs)
                )
            }
        }
    }
}

@Composable
private fun ColorToken(label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth().height(42.dp).clip(QfShape.medium).background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "iOS 控件画廊", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
internal fun IosControlsPreview() {
    var demoSwitch by remember { mutableStateOf(true) }
    var demoSlider by remember { mutableStateOf(0.62f) }

    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.IOS) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("iOS 控件", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "开关、滑杆、日期滚轮都按 iOS 的分组白卡、发丝线和系统色实现。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("精确开关", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("51×31dp 轨道，44dp 触控", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = demoSwitch, onCheckedChange = { demoSwitch = it })
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("滑杆", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            QfSlider(
                                value = demoSlider,
                                onValueChange = { demoSlider = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "4dp 轨道 / 28dp 白色圆钮",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                QfIosDatePickerCard(
                    initialDate = LocalDate.of(2026, 12, 13),
                    onDateSelected = {},
                    onDismissRequest = {},
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
