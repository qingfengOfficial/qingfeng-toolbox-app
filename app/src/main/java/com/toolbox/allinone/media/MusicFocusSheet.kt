package com.toolbox.allinone.media

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfSwitch

/** R94：播放方式 / 打断与恢复设置的本机持久化（qf_music_focus），默认值保持旧版焦点行为。 */
object MusicFocusStore {
    private const val PREFS = "qf_music_focus"
    private const val KEY_MIX = "mix_with_others"
    private const val KEY_DUCK_OTHERS = "duck_others"
    private const val KEY_ON_LOSS = "on_loss"
    private const val KEY_ON_DUCK = "on_duck"
    private const val KEY_ON_TRANSIENT = "on_transient"
    private const val KEY_DUCK_PERCENT = "duck_level_percent"
    private const val KEY_RESUME_INTERRUPTION = "resume_after_interruption"
    private const val KEY_RESUME_OTHERS = "resume_after_others"
    private const val KEY_RESUME_WINDOW = "resume_others_window_minutes"
    private const val KEY_NOISY = "pause_on_noisy"

    fun load(context: Context): MusicFocusConfig {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = MusicFocusConfig()
        return MusicFocusRules.sanitize(
            MusicFocusConfig(
                mixWithOthers = prefs.getBoolean(KEY_MIX, defaults.mixWithOthers),
                duckOthers = prefs.getBoolean(KEY_DUCK_OTHERS, defaults.duckOthers),
                onLoss = readReaction(prefs.getString(KEY_ON_LOSS, null), defaults.onLoss),
                onDuck = readReaction(prefs.getString(KEY_ON_DUCK, null), defaults.onDuck),
                onTransient = readReaction(prefs.getString(KEY_ON_TRANSIENT, null), defaults.onTransient),
                duckLevelPercent = prefs.getInt(KEY_DUCK_PERCENT, defaults.duckLevelPercent),
                resumeAfterInterruption = prefs.getBoolean(
                    KEY_RESUME_INTERRUPTION,
                    defaults.resumeAfterInterruption,
                ),
                resumeAfterOthers = prefs.getBoolean(KEY_RESUME_OTHERS, defaults.resumeAfterOthers),
                resumeOthersWindowMinutes = prefs.getInt(
                    KEY_RESUME_WINDOW,
                    defaults.resumeOthersWindowMinutes,
                ),
                pauseOnNoisy = prefs.getBoolean(KEY_NOISY, defaults.pauseOnNoisy),
            )
        )
    }

    fun save(context: Context, config: MusicFocusConfig): MusicFocusConfig {
        val normalized = MusicFocusRules.sanitize(config)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MIX, normalized.mixWithOthers)
            .putBoolean(KEY_DUCK_OTHERS, normalized.duckOthers)
            .putString(KEY_ON_LOSS, normalized.onLoss.name)
            .putString(KEY_ON_DUCK, normalized.onDuck.name)
            .putString(KEY_ON_TRANSIENT, normalized.onTransient.name)
            .putInt(KEY_DUCK_PERCENT, normalized.duckLevelPercent)
            .putBoolean(KEY_RESUME_INTERRUPTION, normalized.resumeAfterInterruption)
            .putBoolean(KEY_RESUME_OTHERS, normalized.resumeAfterOthers)
            .putInt(KEY_RESUME_WINDOW, normalized.resumeOthersWindowMinutes)
            .putBoolean(KEY_NOISY, normalized.pauseOnNoisy)
            .apply()
        MusicFocusRuntime.update(normalized)
        return normalized
    }

    private fun readReaction(raw: String?, fallback: MusicFocusReaction): MusicFocusReaction =
        MusicFocusReaction.values().firstOrNull { it.name == raw } ?: fallback
}

/** 保存播放方式设置并让播放仓库立即重算当前焦点请求。 */
fun saveAndApplyMusicFocusConfig(context: Context, config: MusicFocusConfig): MusicFocusConfig {
    val saved = MusicFocusStore.save(context, config)
    runCatching { AppContainer.from(context).media.refreshMusicFocusPolicy() }
    return saved
}

/**
 * R94「与其他应用一起播放」设置面板：
 * 播放方式（混音 / 降低其他应用音量）、打断响应（LOSS / 提示音 / 短暂打断）、降低后的音量、
 * 通话时暂停（始终开启）、打断结束后继续、其他应用停止后继续与等待时限、耳机断开时暂停。
 * 每次改动立即保存并应用；底部「确定」只关闭面板。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFocusSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(MusicFocusStore.load(context)) }

    fun commit(next: MusicFocusConfig) {
        config = runCatching { saveAndApplyMusicFocusConfig(context, next) }
            .getOrDefault(MusicFocusRules.sanitize(next))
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
            Text(
                MusicFocusText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            Text(
                MusicFocusText.MODE,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(10.dp))
            FocusSwitchRow(
                title = MusicFocusText.MIX,
                desc = MusicFocusText.MIX_DESC,
                checked = config.mixWithOthers,
                onCheckedChange = { commit(config.copy(mixWithOthers = it)) },
            )
            Spacer(Modifier.height(10.dp))
            FocusSwitchRow(
                title = MusicFocusText.DUCK_OTHERS,
                desc = MusicFocusText.DUCK_OTHERS_DESC,
                checked = config.duckOthers,
                onCheckedChange = { commit(config.copy(duckOthers = it)) },
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    MusicFocusRules.summary(config),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "${MusicFocusText.DUCK_LEVEL} · ${MusicFocusRules.duckPercentLabel(config.duckLevelPercent)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            FocusIntRow(
                options = MusicFocusRules.DUCK_PRESETS,
                selected = config.duckLevelPercent,
                label = { MusicFocusRules.duckPercentLabel(it) },
                onSelect = { commit(config.copy(duckLevelPercent = it)) },
            )

            Spacer(Modifier.height(20.dp))
            Text(
                MusicFocusText.INTERRUPTIONS,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                MusicFocusText.OTHERS,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            FocusReactionBlock(
                title = MusicFocusText.ON_LOSS,
                selected = config.onLoss,
                onSelect = { commit(config.copy(onLoss = it)) },
            )
            FocusReactionBlock(
                title = MusicFocusText.ON_DUCK,
                selected = config.onDuck,
                onSelect = { commit(config.copy(onDuck = it)) },
            )
            FocusReactionBlock(
                title = MusicFocusText.ON_TRANSIENT,
                selected = config.onTransient,
                onSelect = { commit(config.copy(onTransient = it)) },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        MusicFocusText.CALLS,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        MusicFocusText.CALLS_DESC,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MusicFocusText.CALLS_LOCKED,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                QfSwitch(
                    checked = true,
                    onCheckedChange = null,
                    enabled = false,
                )
            }

            Spacer(Modifier.height(18.dp))
            FocusSwitchRow(
                title = MusicFocusText.RESUME,
                desc = MusicFocusText.RESUME_DESC,
                checked = config.resumeAfterInterruption,
                onCheckedChange = { commit(config.copy(resumeAfterInterruption = it)) },
            )
            Spacer(Modifier.height(12.dp))
            FocusSwitchRow(
                title = MusicFocusText.RESUME_OTHERS,
                desc = MusicFocusRules.resumeOthersText(config.resumeOthersWindowMinutes),
                checked = config.resumeAfterOthers,
                onCheckedChange = { commit(config.copy(resumeAfterOthers = it)) },
            )
            if (config.resumeAfterOthers) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "${MusicFocusText.RESUME_WINDOW} · ${MusicFocusRules.resumeWindowLabel(config.resumeOthersWindowMinutes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                FocusIntRow(
                    options = MusicFocusRules.RESUME_WINDOW_PRESETS,
                    selected = config.resumeOthersWindowMinutes,
                    label = { MusicFocusRules.resumeWindowLabel(it) },
                    onSelect = { commit(config.copy(resumeOthersWindowMinutes = it)) },
                )
            }

            Spacer(Modifier.height(18.dp))
            FocusSwitchRow(
                title = MusicFocusText.NOISY,
                desc = MusicFocusText.NOISY_DESC,
                checked = config.pauseOnNoisy,
                onCheckedChange = { commit(config.copy(pauseOnNoisy = it)) },
            )

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(MusicFocusText.DONE)
            }
        }
    }
}

@Composable
private fun FocusSwitchRow(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        QfSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun FocusReactionBlock(
    title: String,
    selected: MusicFocusReaction,
    onSelect: (MusicFocusReaction) -> Unit,
) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(6.dp))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MusicFocusRules.reactionOptions().forEach { reaction ->
                val active = reaction == selected
                TextButton(
                    onClick = { onSelect(reaction) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        MusicFocusRules.reactionLabel(reaction),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun FocusIntRow(
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { value ->
                val active = value == selected
                TextButton(
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        label(value),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}