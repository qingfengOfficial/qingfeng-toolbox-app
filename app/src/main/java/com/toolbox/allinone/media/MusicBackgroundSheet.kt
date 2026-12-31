package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/**
 * R97「后台播放」面板：展示播放通知、通知通道、忽略电池优化、系统后台限制与自启动入口，
 * 点按各项跳系统设置；返回后点「刷新状态」重新读取。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicBackgroundSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(MusicBackgroundController.readState(context)) }
    val healthy = MusicBackgroundRules.isHealthy(state)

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
                MusicBackgroundText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                color = if (healthy) Color(0xFF1F7A4D).copy(alpha = 0.14f) else Color(0xFFB45309).copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        MusicBackgroundRules.statusLabel(state),
                        color = if (healthy) Color(0xFF1F9D63) else Color(0xFFD97706),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MusicBackgroundRules.statusText(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            MusicBackgroundRow(
                title = MusicBackgroundText.NOTIFICATIONS,
                status = MusicBackgroundRules.notificationLabel(state.notificationsEnabled),
                desc = if (state.notificationsEnabled) MusicBackgroundText.NOTIFICATIONS_ON else MusicBackgroundText.NOTIFICATIONS_OFF,
                onClick = {
                    val opened = if (!state.channelEnabled) {
                        MusicBackgroundController.openChannelSettings(context).also {
                            if (!it) MusicBackgroundController.openNotificationSettings(context)
                        }
                    } else {
                        MusicBackgroundController.openNotificationSettings(context)
                    }
                    if (!opened) MusicBackgroundController.openAppDetails(context)
                    state = MusicBackgroundController.readState(context)
                },
            )
            if (!state.channelEnabled) {
                Text(
                    MusicBackgroundRules.channelText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
            MusicBackgroundRow(
                title = MusicBackgroundText.BATTERY_OPT,
                status = MusicBackgroundRules.batteryOptLabel(state.ignoringBatteryOptimizations),
                desc = if (state.ignoringBatteryOptimizations) MusicBackgroundText.BATTERY_OPT_ON else MusicBackgroundText.BATTERY_OPT_OFF,
                onClick = {
                    if (!MusicBackgroundController.openBatteryOptimizationSettings(context)) {
                        MusicBackgroundController.openAppDetails(context)
                    }
                    state = MusicBackgroundController.readState(context)
                },
            )
            MusicBackgroundRow(
                title = MusicBackgroundText.POWER,
                status = if (state.backgroundRestricted) MusicBackgroundText.RESTRICTED else MusicBackgroundText.OK,
                desc = MusicBackgroundText.POWER_DESC,
                onClick = {
                    MusicBackgroundController.openAppDetails(context)
                    state = MusicBackgroundController.readState(context)
                },
            )
            MusicBackgroundRow(
                title = MusicBackgroundText.AUTOSTART,
                status = MusicBackgroundText.AUTOSTART_DESC,
                desc = MusicBackgroundText.AUTOSTART_DESC,
                onClick = {
                    MusicBackgroundController.openAutostartSettings(context)
                    state = MusicBackgroundController.readState(context)
                },
            )
            MusicBackgroundRow(
                title = MusicBackgroundText.DETAILS,
                status = MusicBackgroundText.DETAILS_DESC,
                desc = MusicBackgroundText.DETAILS_DESC,
                onClick = {
                    MusicBackgroundController.openAppDetails(context)
                    state = MusicBackgroundController.readState(context)
                },
            )

            Spacer(Modifier.height(12.dp))
            Text(
                MusicBackgroundText.STEPS,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            val pending = MusicBackgroundRules.pendingSteps(state)
            Text(
                if (pending.isEmpty()) MusicBackgroundText.OK_TEXT else pending.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!healthy && state.backgroundRestricted) {
                Spacer(Modifier.height(8.dp))
                Text(
                    MusicBackgroundText.BLOCKED_TEXT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { state = MusicBackgroundController.readState(context) }) {
                    Text(MusicBackgroundText.REFRESH)
                }
                TextButton(onClick = onDismiss) {
                    Text(MusicBackgroundText.CLOSE)
                }
            }
        }
    }
}

@Composable
private fun MusicBackgroundRow(
    title: String,
    status: String,
    desc: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        onClick = onClick,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    status,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
