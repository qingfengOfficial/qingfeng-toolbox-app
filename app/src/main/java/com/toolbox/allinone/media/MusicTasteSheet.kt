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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/**
 * R104「推荐偏好 / 首次偏好引导」面板。
 * onboarding=true 时展示首次引导（可跳过），否则展示偏好编辑与听歌数据入口。
 */
@Composable
fun MusicTasteSheet(
    taste: MusicTasteSettings,
    candidates: List<String>,
    onboarding: Boolean,
    onSave: (MusicTasteSettings) -> Boolean,
    onSkip: (() -> Unit)? = null,
    onOpenTasteData: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    MochiMaterialTheme(useMochiControls = true) {
        MusicTasteSheetContent(taste, candidates, onboarding, onSave, onSkip, onOpenTasteData, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicTasteSheetContent(
    taste: MusicTasteSettings,
    candidates: List<String>,
    onboarding: Boolean,
    onSave: (MusicTasteSettings) -> Boolean,
    onSkip: (() -> Unit)? = null,
    onOpenTasteData: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var selectedArtists by remember(taste, onboarding) { mutableStateOf(taste.likedArtists) }
    var selectedLanguages by remember(taste, onboarding) { mutableStateOf(taste.likedLanguages) }
    var saveError by remember(taste, onboarding) { mutableStateOf<String?>(null) }

    fun save() {
        val next = MusicTasteSettings(
            likedArtists = selectedArtists,
            likedLanguages = selectedLanguages,
            onboardingDone = true,
            updatedAt = System.currentTimeMillis(),
        ).sanitized()
        val ok = onSave(next)
        if (ok) {
            saveError = null
            onDismiss()
        } else {
            saveError = if (onboarding) MusicOnboardingText.FAILED else MusicTasteText.SAVE_FAILED
        }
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
                if (onboarding) MusicOnboardingText.TITLE else MusicTasteText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (onboarding) MusicTasteRules.formatHint() else MusicTasteText.SIGNED_OUT + " · 当前为本机模式",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (onboarding) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "${MusicOnboardingText.ARTISTS} ${MusicTasteRules.formatSelected(selectedArtists.size)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                MusicTasteText.LANGUAGES,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicTasteRules.LANGUAGES) { language ->
                    val selected = language in selectedLanguages
                    MochiChip(
                        label = language,
                        selected = selected,
                        onClick = {
                            saveError = null
                            selectedLanguages = if (selected) selectedLanguages - language else selectedLanguages + language
                        },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (onboarding) "${MusicOnboardingText.ARTISTS}（${selectedArtists.size}）"
                    else MusicTasteText.ARTISTS,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    MusicTasteRules.formatSelected(selectedArtists.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            if (candidates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        MusicTasteText.ARTISTS_EMPTY + "：先播放或收藏几首歌，这里会出现歌手候选。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                candidates.chunked(2).forEach { pair ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { artist ->
                            val selected = artist in selectedArtists
                            MochiChip(
                                label = artist,
                                selected = selected,
                                onClick = {
                                    saveError = null
                                    selectedArtists = if (selected) selectedArtists - artist else selectedArtists + artist
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "已选歌手会提升推荐加权；取消选择后恢复常规排序。语种按标题/歌手文字特征估算并加权，不是语言识别。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!onboarding && onOpenTasteData != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenTasteData()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            MusicTasteText.DATA,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            "查看本机听歌画像",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            saveError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onboarding && onSkip != null) {
                    TextButton(
                        onClick = {
                            onSkip()
                            onDismiss()
                        },
                    ) { Text(MusicOnboardingText.SKIP) }
                    Spacer(Modifier.weight(1f))
                } else if (!onboarding) {
                    TextButton(onClick = onDismiss) { Text(MusicOnboardingText.DONE) }
                    Spacer(Modifier.weight(1f))
                }
                TastePrimaryButton(
                    text = if (onboarding) MusicOnboardingText.SAVE else MusicTasteText.RECOMMEND,
                    onClick = { save() },
                )
            }
        }
    }
}

@Composable
private fun TastePrimaryButton(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}