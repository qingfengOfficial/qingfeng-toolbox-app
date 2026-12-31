package com.toolbox.allinone.media

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import ui.feice.mochi.basic.MochiTextField


/** R93：边听边缓存开关与上限的本机持久化（默认开启 + 512 MB，兼容旧版本行为）。 */
object MusicCacheStore {
    private const val PREFS = "qf_music_cache"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LIMIT = "limit_bytes"

    fun load(context: Context): MusicCacheConfig {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val rawLimit = prefs.getLong(KEY_LIMIT, MusicCacheRules.DEFAULT_BYTES)
        return MusicCacheConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            limitBytes = MusicCacheRules.normalizeLimitBytes(rawLimit),
        )
    }

    fun save(context: Context, config: MusicCacheConfig): MusicCacheConfig {
        val normalized = config.copy(limitBytes = MusicCacheRules.normalizeLimitBytes(config.limitBytes))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, normalized.enabled)
            .putLong(KEY_LIMIT, normalized.limitBytes)
            .apply()
        MusicCacheRuntime.update(normalized)
        return normalized
    }
}

/** 保存缓存设置并让播放仓库立即应用（固定上限时同步裁剪已有缓存）。 */
fun saveAndApplyMusicCacheConfig(context: Context, config: MusicCacheConfig): MusicCacheConfig {
    val saved = MusicCacheStore.save(context, config)
    runCatching { AppContainer.from(context).media.refreshMusicCachePolicy() }
    return saved
}

private const val CUSTOM_OPTION = Long.MIN_VALUE

/**
 * R93 缓存设置面板：边听边缓存开关、预设/自定义上限、无上限（保留系统可用空间）、
 * 当前占用与清除缓存（二次确认）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicCacheSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { AppContainer.from(context) }
    var config by remember { mutableStateOf(MusicCacheStore.load(context)) }
    var cacheSize by remember {
        mutableStateOf(runCatching { container.media.musicCacheSizeBytes() }.getOrDefault(0L))
    }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }

    fun refreshSize() {
        cacheSize = runCatching { container.media.musicCacheSizeBytes() }.getOrDefault(cacheSize)
    }

    fun commit(next: MusicCacheConfig) {
        config = runCatching { saveAndApplyMusicCacheConfig(context, next) }.getOrDefault(next)
        refreshSize()
        notice = null
    }

    val customSelected = !MusicCacheRules.isUnlimited(config.limitBytes) &&
        config.limitBytes !in MusicCacheRules.PRESETS_BYTES
    val selectedOption = when {
        customSelected -> CUSTOM_OPTION
        else -> config.limitBytes
    }
    val options = MusicCacheRules.PRESETS_BYTES.map { it to MusicCacheRules.formatBytes(it) } +
        listOf(
            MusicCacheRules.UNLIMITED_BYTES to MusicCacheText.UNLIMITED,
            CUSTOM_OPTION to MusicCacheText.CUSTOM,
        )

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
                MusicCacheText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        MusicCacheText.TOGGLE,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        MusicCacheText.TOGGLE_DESC,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                QfSwitch(
                    checked = config.enabled,
                    onCheckedChange = { commit(config.copy(enabled = it)) },
                )
            }
            if (!config.enabled) {
                Spacer(Modifier.height(6.dp))
                Text(
                    MusicCacheText.DISABLED_HINT,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                MusicCacheText.LIMIT,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                MusicCacheRules.rangeText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            CacheChoiceGrid(
                options = options,
                selected = selectedOption,
                onSelect = { picked ->
                    if (picked == CUSTOM_OPTION) {
                        customInput = if (MusicCacheRules.isUnlimited(config.limitBytes)) {
                            "512"
                        } else {
                            ((config.limitBytes + MusicCacheRules.MB / 2) / MusicCacheRules.MB).toString()
                        }
                        customError = null
                        showCustom = true
                    } else {
                        commit(config.copy(limitBytes = picked))
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                MusicCacheRules.reserveText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            MusicCacheText.CURRENT,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (cacheSize <= 0L) MusicCacheText.EMPTY
                            else MusicCacheRules.formatBytes(cacheSize),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(
                        onClick = { confirmClear = true },
                        enabled = cacheSize > 0L,
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(MusicCacheText.CLEAR)
                    }
                }
            }

            notice?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(MusicCacheText.CONFIRM)
            }
        }
    }

    if (showCustom) {
        AlertDialog(
            onDismissRequest = { showCustom = false },
            title = { Text(MusicCacheText.CUSTOM_TITLE) },
            text = {
                Column {
                    MochiTextField(
                        value = customInput,
                        onValueChange = {
                            customInput = it
                            customError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = MusicCacheText.CUSTOM_HINT,
                        singleLine = true,
                        error = if (customError != null) "输入有误" else null,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        customError ?: MusicCacheRules.rangeText(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (customError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MusicCacheRules.reserveText(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val check = MusicCacheRules.validateMegabytes(customInput)
                        val bytes = check.bytes
                        if (check.error == MusicCacheLimitError.OK && bytes != null) {
                            commit(config.copy(limitBytes = bytes))
                            notice = MusicCacheText.LIMIT_SAVED
                            showCustom = false
                        } else {
                            customError = MusicCacheRules.errorMessage(check.error)
                        }
                    },
                ) {
                    Text(MusicCacheText.CUSTOM_APPLY)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustom = false }) {
                    Text(MusicCacheText.CANCEL)
                }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(MusicCacheText.CLEAR_CONFIRM_TITLE) },
            text = { Text(MusicCacheText.CLEAR_CONFIRM_TEXT) },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching { container.media.clearMusicCache() }
                        refreshSize()
                        notice = MusicCacheText.CLEARED
                        confirmClear = false
                    },
                ) {
                    Text(MusicCacheText.CONFIRM)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(MusicCacheText.CANCEL)
                }
            },
        )
    }
}

@Composable
private fun CacheChoiceGrid(
    options: List<Pair<Long, String>>,
    selected: Long,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (value, label) ->
                    val active = value == selected
                    TextButton(
                        onClick = { onSelect(value) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            label,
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
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}