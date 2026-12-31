/*
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Equalizer presets and band layout follow MeloX-Android (https://github.com/lladlam/MeloX-Android);
 * see MusicEqualizer.kt for the full attribution. The Compose UI here is written for Qingfeng Toolbox.
 */
package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfSlider as Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip


/** Returns a copy where one band was edited; editing a built-in preset forks it into "Custom". */
private fun MusicEqualizerPreferences.Settings.withBand(index: Int, gain: Float): MusicEqualizerPreferences.Settings {
    val gains = effectiveGains().toMutableList()
    if (index !in gains.indices) return this
    gains[index] = gain.coerceIn(-MusicEqualizerPreferences.GAIN_LIMIT_DB, MusicEqualizerPreferences.GAIN_LIMIT_DB)
    return copy(preset = MusicEqualizerPreferences.PRESET_CUSTOM, customGains = gains)
}

private fun formatDb(value: Float): String = String.format(Locale.US, "%+.0f dB", value)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicEqualizerSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(MusicEqualizerPreferences.load(context)) }
    var showSoundSheet by remember { mutableStateOf(false) }

    // Persist + push to the live audio effect. Called on discrete changes and when a drag finishes.
    fun commit(next: MusicEqualizerPreferences.Settings) {
        settings = next
        MusicEqualizerPreferences.save(context, next)
        MusicEqualizerHub.reapply()
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("音效均衡器", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "10 段均衡，作用于音乐播放；部分蓝牙/USB 输出或机型可能不支持系统均衡器",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                QfSwitch(checked = settings.enabled, onCheckedChange = { commit(settings.copy(enabled = it)) })
            }

            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { showSoundSheet = true }) {
                Text(MusicSoundText.EFFECT_ENHANCE + " · " + MusicSoundText.EFFECT_DYNAMICS)
            }

            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicEqualizerPreferences.PRESETS.keys.toList()) { preset ->
                    MochiChip(
                        label = MusicEqualizerPreferences.presetLabel(preset),
                        selected = settings.preset == preset,
                        onClick = { commit(settings.copy(preset = preset)) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("前级增益", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    formatDb(settings.preampDb),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            QfSlider(
                value = settings.preampDb,
                onValueChange = { settings = settings.copy(preampDb = it) },
                onValueChangeFinished = { commit(settings) },
                valueRange = -MusicEqualizerPreferences.GAIN_LIMIT_DB..MusicEqualizerPreferences.GAIN_LIMIT_DB,
                steps = 23,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))
            val gains = settings.effectiveGains()
            repeat(MusicEqualizerPreferences.BAND_COUNT) { index ->
                val gain = gains.getOrElse(index) { 0f }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        MusicEqualizerPreferences.bandLabel(index),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(56.dp),
                    )
                    QfSlider(
                        value = gain,
                        onValueChange = { settings = settings.withBand(index, it) },
                        onValueChangeFinished = { commit(settings) },
                        valueRange = -MusicEqualizerPreferences.GAIN_LIMIT_DB..MusicEqualizerPreferences.GAIN_LIMIT_DB,
                        steps = 23,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatDb(gain),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(52.dp),
                    )
                }
            }
        }
    }
    if (showSoundSheet) {
        MusicSoundSheet(onDismiss = {
            showSoundSheet = false
            settings = MusicEqualizerPreferences.load(context)
        })
    }
}
