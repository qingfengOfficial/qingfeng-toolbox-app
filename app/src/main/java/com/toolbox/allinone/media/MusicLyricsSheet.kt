package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import ui.feice.mochi.basic.MochiChip


/** R103「歌词样式」面板：文字、布局动效、颜色、字体与歌词操作。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLyricsSheet(
    style: MusicLyricsStyle,
    offsetSummary: String,
    onStyleChange: (MusicLyricsStyle) -> Unit,
    onImportFont: () -> Unit,
    onDeleteFont: () -> Unit,
    onOpenOffset: () -> Unit,
    onCopyLyrics: () -> Unit,
    onExportLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onDismiss: () -> Unit,
) {
    var resetConfirm by remember { mutableStateOf(false) }
    var deleteFontConfirm by remember { mutableStateOf(false) }

    fun commit(next: MusicLyricsStyle) {
        onStyleChange(MusicLyricsRules.sanitize(next))
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        MusicLyricsText.STYLE,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        MusicLyricsRules.styleSummary(style) + " · " + MusicLyricsRules.fontLabel(style),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { resetConfirm = true }) {
                    Text(MusicLyricsText.RESET)
                }
            }

            Spacer(Modifier.height(10.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_TEXT)
            LyricsSliderRow(
                label = MusicLyricsText.SIZE,
                valueText = "${style.fontSize} sp",
            ) {
                Slider(
                    value = style.fontSize.toFloat(),
                    onValueChange = { commit(style.copy(fontSize = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_FONT_SIZE.toFloat()..MusicLyricsRules.MAX_FONT_SIZE.toFloat(),
                    steps = MusicLyricsRules.MAX_FONT_SIZE - MusicLyricsRules.MIN_FONT_SIZE - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                MusicLyricsText.WEIGHT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            LyricsChipRow(
                items = MusicLyricsWeight.values().toList(),
                selected = style.weight,
                label = { MusicLyricsRules.weightLabel(it) },
                onSelect = { commit(style.copy(weight = it)) },
            )
            LyricsSliderRow(
                label = MusicLyricsText.LINE_HEIGHT,
                valueText = "${style.lineHeightPercent}%",
            ) {
                Slider(
                    value = style.lineHeightPercent.toFloat(),
                    onValueChange = { commit(style.copy(lineHeightPercent = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_LINE_HEIGHT.toFloat()..MusicLyricsRules.MAX_LINE_HEIGHT.toFloat(),
                    steps = 19,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LyricsSliderRow(
                label = MusicLyricsText.LETTER_SPACING,
                valueText = "${style.letterSpacing} sp",
            ) {
                Slider(
                    value = style.letterSpacing,
                    onValueChange = { commit(style.copy(letterSpacing = (it * 2f).roundToInt() / 2f)) },
                    valueRange = MusicLyricsRules.MIN_LETTER_SPACING..MusicLyricsRules.MAX_LETTER_SPACING,
                    steps = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_LAYOUT)
            LyricsSliderRow(
                label = MusicLyricsText.ANCHOR,
                valueText = MusicLyricsRules.anchorText(style),
            ) {
                Slider(
                    value = style.anchor.toFloat(),
                    onValueChange = { commit(style.copy(anchor = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_ANCHOR.toFloat()..MusicLyricsRules.MAX_ANCHOR.toFloat(),
                    steps = MusicLyricsRules.MAX_ANCHOR - MusicLyricsRules.MIN_ANCHOR - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LyricsSliderRow(
                label = MusicLyricsText.SCROLL_DURATION,
                valueText = MusicLyricsRules.scrollDurationText(style),
            ) {
                Slider(
                    value = style.scrollDurationMs.toFloat(),
                    onValueChange = { commit(style.copy(scrollDurationMs = (it / 50f).roundToInt() * 50)) },
                    valueRange = MusicLyricsRules.MIN_SCROLL_DURATION.toFloat()..MusicLyricsRules.MAX_SCROLL_DURATION.toFloat(),
                    steps = 11,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LyricsSwitchRow(
                title = MusicLyricsText.FADE,
                checked = style.fadeEnabled,
                onCheckedChange = { commit(style.copy(fadeEnabled = it)) },
            )
            LyricsSwitchRow(
                title = MusicLyricsText.BLUR,
                checked = style.blurEnabled,
                onCheckedChange = { commit(style.copy(blurEnabled = it)) },
            )
            if (style.blurEnabled) {
                LyricsSliderRow(
                    label = MusicLyricsText.BLUR_STRENGTH,
                    valueText = "${style.blurStrength} dp",
                ) {
                    Slider(
                        value = style.blurStrength.toFloat(),
                        onValueChange = { commit(style.copy(blurStrength = it.roundToInt())) },
                        valueRange = MusicLyricsRules.MIN_BLUR.toFloat()..MusicLyricsRules.MAX_BLUR.toFloat(),
                        steps = MusicLyricsRules.MAX_BLUR - MusicLyricsRules.MIN_BLUR - 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            LyricsSwitchRow(
                title = MusicLyricsText.GLOW,
                checked = style.glowEnabled,
                onCheckedChange = { commit(style.copy(glowEnabled = it)) },
            )
            LyricsSwitchRow(
                title = MusicLyricsText.SIMPLE_PAGE,
                desc = MusicLyricsText.SIMPLE_PAGE_SUMMARY,
                checked = style.simplePage,
                onCheckedChange = { commit(style.copy(simplePage = it)) },
            )

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_CAPTIONS)
            LyricsSwitchRow(
                title = MusicLyricsText.TRANSLATION,
                checked = style.showTranslation,
                onCheckedChange = { commit(style.copy(showTranslation = it)) },
            )
            LyricsSliderRow(
                label = MusicLyricsText.TRANSLATION_SIZE,
                valueText = "${style.translationSize} sp",
            ) {
                Slider(
                    value = style.translationSize.toFloat(),
                    onValueChange = { commit(style.copy(translationSize = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_TRANSLATION_SIZE.toFloat()..MusicLyricsRules.MAX_TRANSLATION_SIZE.toFloat(),
                    steps = MusicLyricsRules.MAX_TRANSLATION_SIZE - MusicLyricsRules.MIN_TRANSLATION_SIZE - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LyricsSwitchRow(
                title = MusicLyricsText.ROMANIZATION,
                checked = style.showRomanization,
                onCheckedChange = { commit(style.copy(showRomanization = it)) },
            )
            LyricsSliderRow(
                label = MusicLyricsText.PHONETIC_SIZE,
                valueText = "${style.phoneticSize} sp",
            ) {
                Slider(
                    value = style.phoneticSize.toFloat(),
                    onValueChange = { commit(style.copy(phoneticSize = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_PHONETIC_SIZE.toFloat()..MusicLyricsRules.MAX_PHONETIC_SIZE.toFloat(),
                    steps = MusicLyricsRules.MAX_PHONETIC_SIZE - MusicLyricsRules.MIN_PHONETIC_SIZE - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LyricsSliderRow(
                label = MusicLyricsText.ACCOMPANIMENT_SIZE,
                valueText = "${style.accompanimentSize} sp",
            ) {
                Slider(
                    value = style.accompanimentSize.toFloat(),
                    onValueChange = { commit(style.copy(accompanimentSize = it.roundToInt())) },
                    valueRange = MusicLyricsRules.MIN_ACCOMPANIMENT_SIZE.toFloat()..MusicLyricsRules.MAX_ACCOMPANIMENT_SIZE.toFloat(),
                    steps = MusicLyricsRules.MAX_ACCOMPANIMENT_SIZE - MusicLyricsRules.MIN_ACCOMPANIMENT_SIZE - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_COLOR)
            LyricsChipRow(
                items = MusicLyricsColorSource.values().toList(),
                selected = style.colorSource,
                label = { MusicLyricsRules.colorSourceLabel(it) },
                onSelect = { commit(style.copy(colorSource = it)) },
            )
            if (style.colorSource == MusicLyricsColorSource.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    MusicLyricsRules.CUSTOM_COLORS.forEach { argb ->
                        val selected = style.customColorArgb == argb
                        Surface(
                            onClick = { commit(style.copy(customColorArgb = argb)) },
                            shape = CircleShape,
                            color = Color(argb),
                            border = BorderStroke(
                                if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.size(30.dp),
                        ) {}
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "逐字播放颜色",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                MusicLyricsRules.KARAOKE_COLORS.forEach { argb ->
                    val selected = style.karaokeColorArgb == argb
                    Surface(
                        onClick = { commit(style.copy(karaokeColorArgb = argb)) },
                        shape = CircleShape,
                        color = Color(argb),
                        border = BorderStroke(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.size(30.dp),
                    ) {}
                }
            }
            Text(
                "歌词逐字播放时，已唱部分使用该颜色，未唱部分保持当前文字颜色；歌词大小可在歌词样式面板的「字号」滑块或歌词页顶部 A- / A+ 快速调整。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_FONT)
            val fontChoices = buildList {
                add(MusicLyricsFont.SYSTEM)
                add(MusicLyricsFont.MONO)
                add(MusicLyricsFont.SERIF)
                if (style.customFontPath.isNotBlank()) add(MusicLyricsFont.CUSTOM)
            }
            LyricsChipRow(
                items = fontChoices,
                selected = if (style.font == MusicLyricsFont.CUSTOM && style.customFontPath.isBlank()) {
                    MusicLyricsFont.SYSTEM
                } else {
                    style.font
                },
                label = { font ->
                    if (font == MusicLyricsFont.CUSTOM) style.customFontName.ifBlank { MusicLyricsText.FONT_DEFAULT }
                    else MusicLyricsRules.fontLabel(style.copy(font = font))
                },
                onSelect = { commit(style.copy(font = it)) },
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (style.customFontPath.isNotBlank()) {
                        "${MusicLyricsText.FONT_IMPORTED}：${style.customFontName.ifBlank { MusicLyricsText.FONT_DEFAULT }}"
                    } else {
                        MusicLyricsRules.fontLabel(style)
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (style.customFontPath.isNotBlank()) {
                    TextButton(onClick = { deleteFontConfirm = true }) {
                        Text(MusicLyricsText.FONT_DELETE, color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onImportFont) {
                    Text(MusicLyricsText.FONT_IMPORT)
                }
            }

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_TIMING)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    offsetSummary.ifBlank { MusicLyricsText.OFFSET_NONE },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenOffset) {
                    Text(MusicLyricsText.OFFSET_TRACK)
                }
            }

            Spacer(Modifier.height(8.dp))
            LyricsSectionTitle(MusicLyricsText.SECTION_OTHER)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    MusicLyricsText.MATCH,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(checked = false, onCheckedChange = null, enabled = false)
            }
            Text(
                MusicLyricsText.MATCH_DESC + " · 当前版本仅展示，不会请求其他平台",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCopyLyrics, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(MusicLyricsText.COPY)
                }
                TextButton(onClick = onExportLyrics, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(MusicLyricsText.EXPORT)
                }
                TextButton(onClick = onImportLyrics, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(MusicLyricsText.IMPORT)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "提示：和声字号会保存并在设置中回显；当前歌词解析结果未单独标记和声行，因此该字号暂不改变逐行渲染。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (resetConfirm) {
        AlertDialog(
            onDismissRequest = { resetConfirm = false },
            title = { Text(MusicLyricsText.RESET) },
            text = { Text(MusicLyricsText.RESET_CONFIRM) },
            confirmButton = {
                TextButton(onClick = {
                    resetConfirm = false
                    commit(MusicLyricsRules.defaultStyle())
                }) { Text(MusicLyricsText.RESET, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { resetConfirm = false }) { Text("取消") }
            },
        )
    }

    if (deleteFontConfirm) {
        AlertDialog(
            onDismissRequest = { deleteFontConfirm = false },
            title = { Text(MusicLyricsText.FONT_DELETE) },
            text = { Text(MusicLyricsRules.formatFontDeleteConfirm(style.customFontName)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteFontConfirm = false
                    onDeleteFont()
                }) { Text(MusicLyricsText.FONT_DELETE, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteFontConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LyricsSectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
    )
}

@Composable
private fun LyricsSliderRow(
    label: String,
    valueText: String,
    content: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    content()
}

@Composable
private fun LyricsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    desc: String? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!desc.isNullOrBlank()) {
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> LyricsChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { item ->
            MochiChip(
                label = label(item),
                selected = item == selected,
                onClick = { onSelect(item) },
            )
        }
    }
}