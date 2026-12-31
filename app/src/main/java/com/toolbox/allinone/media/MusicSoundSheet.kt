package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch as Switch

private fun soundDb(value: Float): String = String.format(Locale.US, "%+.1f dB", value)

/** R100「音效增强」面板：十段均衡预设（真实桥接系统均衡器）+ 压限/环绕/设备适配配置（仅保存，标注边界）。 */
@Composable
fun MusicSoundSheet(onDismiss: () -> Unit) {
    MochiMaterialTheme(useMochiControls = true) { MusicSoundSheetContent(onDismiss) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicSoundSheetContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settings by remember {
        mutableStateOf(MusicSoundController.importFromEqualizer(context))
    }
    var resetConfirm by remember { mutableStateOf(false) }

    fun commit(next: MusicSoundSettings) {
        settings = MusicSoundController.apply(context, next)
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
                    Text(MusicSoundText.EFFECT_ENHANCE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        MusicSoundText.EFFECT_CUSTOM_SUMMARY,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.enabled, onCheckedChange = {
                    commit(settings.copy(enabled = it))
                })
            }

            Spacer(Modifier.height(12.dp))
            Text(MusicSoundText.EFFECT_EQUALIZER, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicSoundRules.EQ_PRESETS, key = { it.id }) { preset ->
                    MochiChip(
                        label = preset.label,
                        selected = settings.presetId == preset.id,
                        onClick = { commit(MusicSoundRules.withPreset(settings, preset.id)) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                MusicSoundRules.presetSummary(settings) + " · " + MusicSoundRules.presetById(settings.presetId).summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Text(MusicSoundText.EFFECT_DEVICES, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicSoundRules.DEVICES, key = { it.id }) { device ->
                    MochiChip(
                        label = device.label,
                        selected = settings.deviceProfileId == device.id,
                        onClick = {
                            commit(settings.copy(deviceProfileId = device.id, presetId = device.recommendedPresetId))
                        },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(MusicSoundText.EFFECT_DYNAMIC, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicSoundRules.DYNAMIC_MODES, key = { it.first }) { (id, label) ->
                    MochiChip(
                        label = label,
                        selected = settings.dynamicMode == id,
                        onClick = { commit(settings.copy(dynamicMode = id)) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(MusicSoundText.EFFECT_COMPRESSOR, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(MusicSoundText.EFFECT_COMPRESSOR_SUMMARY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.compressorEnabled, onCheckedChange = {
                    commit(settings.copy(compressorEnabled = it))
                })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(MusicSoundText.EFFECT_AUTO_MAKEUP, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(
                    MusicSoundRules.autoMakeupText(settings),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Switch(checked = settings.autoMakeup, onCheckedChange = {
                    commit(settings.copy(autoMakeup = it))
                })
            }
            Text(
                MusicSoundText.EFFECT_THRESHOLD + " " + soundDb(settings.compressorThresholdDb) +
                    " · " + MusicSoundText.EFFECT_RATIO + " " + String.format(Locale.US, "%.1f", settings.compressorRatio) +
                    " · " + MusicSoundText.EFFECT_ATTACK + " ${settings.compressorAttackMs}ms" +
                    " · " + MusicSoundText.EFFECT_RELEASE + " ${settings.compressorReleaseMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(MusicSoundText.EFFECT_LIMITER, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(MusicSoundText.EFFECT_LIMITER_SUMMARY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.limiterEnabled, onCheckedChange = {
                    commit(settings.copy(limiterEnabled = it))
                })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(MusicSoundText.EFFECT_CEILING + " · " + soundDb(settings.limiterCeilingDb), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                listOf(-3f, -1f, 0f).forEach { ceiling ->
                    val selected = settings.limiterCeilingDb == ceiling
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        onClick = { commit(settings.copy(limiterCeilingDb = ceiling)) },
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Text(soundDb(ceiling), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(MusicSoundText.EFFECT_SURROUND, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${settings.surroundLevel}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.surroundEnabled, onCheckedChange = {
                    commit(settings.copy(surroundEnabled = it))
                })
            }
            Slider(
                value = settings.surroundLevel.toFloat(),
                onValueChange = { settings = settings.copy(surroundLevel = it.toInt()) },
                onValueChangeFinished = { commit(settings) },
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))
            Text(
                MusicSoundText.EFFECT_METER_LIVE + " · " + MusicSoundRules.meterText(settings) +
                    " · " + MusicSoundText.EFFECT_METER_OUTPUT + " " + soundDb(MusicSoundRules.estimatedOutputPeakDb(settings)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                MusicSoundText.EFFECT_PARTIAL,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (resetConfirm) {
                    Text(
                        MusicSoundText.EFFECT_RESET_CONFIRM,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        resetConfirm = false
                        commit(MusicSoundRules.resetCustom(settings))
                    }) { Text(MusicSoundText.EFFECT_RESET) }
                    TextButton(onClick = { resetConfirm = false }) { Text("取消") }
                } else {
                    Text(
                        MusicSoundRules.statusSummary(settings),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { resetConfirm = true }) { Text(MusicSoundText.EFFECT_RESET) }
                }
            }
        }
    }
}
