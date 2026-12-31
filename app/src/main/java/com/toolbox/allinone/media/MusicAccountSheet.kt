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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



/** R102「平台账号工具」面板：核实登录、导入 Cookie、切换登录方式与退出确认。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAccountSheet(
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    val loggedIn = remember(tick) { MusicAccountPlatform.entries.associateWith { MusicAccountRepository.isLoggedIn(context, it) } }
    val profiles = remember(tick) { MusicAccountPlatform.entries.associateWith { MusicAccountRepository.cachedProfile(context, it) } }
    val states = remember(tick) { MusicAccountStore.states(context) }
    var cookieTarget by remember { mutableStateOf<MusicAccountPlatform?>(null) }
    var cookieInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var verifyRunning by remember { mutableStateOf<MusicAccountPlatform?>(null) }
    var logoutTarget by remember { mutableStateOf<MusicAccountPlatform?>(null) }

    fun reload() {
        tick++
        onChanged()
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
            Text(MusicAccountText.TITLE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                MusicAccountText.ENTRY_SUMMARY,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            message?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            Spacer(Modifier.height(10.dp))
            MusicAccountPlatform.entries.forEach { platform ->
                val isIn = loggedIn[platform] == true
                val profile = profiles[platform]
                val state = states[platform.id]
                val preferred = remember(tick, platform) { MusicAccountStore.preferredMethod(context, platform) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    platform.title + if (isIn) " · " + MusicAccountText.SIGNED_IN else " · " + MusicAccountText.SIGNED_OUT,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    buildString {
                                        if (profile?.nickname?.isNotBlank() == true) append(profile.nickname).append(" · ")
                                        if (profile?.vip == true) append(MusicAccountText.VIP).append(" · ")
                                        append(MusicAccountRules.verifyStatusLabel(state?.status ?: if (isIn) "unverified" else "signed_out"))
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isIn) {
                                TextButton(
                                    enabled = verifyRunning == null,
                                    onClick = {
                                        verifyRunning = platform
                                        message = null
                                        scope.launch {
                                            val result = MusicAccountController.verify(context, platform)
                                            verifyRunning = null
                                            message = platform.title + " · " + result.detail
                                            reload()
                                        }
                                    },
                                ) { Text(if (verifyRunning == platform) MusicAccountText.WEB_SAVING else MusicAccountText.VERIFY) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MusicAccountRules.supportedMethods(platform).forEach { method ->
                                MochiChip(
                                    label = method.label,
                                    selected = preferred == method.id,
                                    onClick = {
                                        MusicAccountStore.savePreferredMethod(context, platform, method.id)
                                        tick++
                                    },
                                )
                            }
                        }
                        if (preferred == MusicAccountRules.METHOD_COOKIE_ID) {
                            Text(
                                MusicAccountText.COOKIE_HINT,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                MusicAccountRules.qrHint(preferred) + " · " + MusicAccountText.WEB_MISSING,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                cookieTarget = if (cookieTarget == platform) null else platform
                                cookieInput = ""
                                message = null
                            }) { Text(if (cookieTarget == platform) "关闭" else MusicAccountText.METHOD_COOKIE) }
                            if (isIn) {
                                if (logoutTarget == platform) {
                                    TextButton(onClick = {
                                        MusicAccountController.logout(context, platform)
                                        logoutTarget = null
                                        message = MusicAccountText.SIGNED_OUT_TOAST
                                        reload()
                                    }) { Text(MusicAccountText.SIGN_OUT_CONFIRM) }
                                    TextButton(onClick = { logoutTarget = null }) { Text("取消") }
                                } else {
                                    TextButton(onClick = { logoutTarget = platform }) { Text(MusicAccountText.SIGN_OUT) }
                                }
                            }
                        }
                        if (cookieTarget == platform) {
                            MochiTextField(
                                value = cookieInput,
                                onValueChange = { cookieInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = MusicAccountText.COOKIE_HINT,
                                singleLine = false,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    enabled = cookieInput.isNotBlank(),
                                    onClick = {
                                        MusicAccountController.importCookies(context, platform, cookieInput)
                                            .onSuccess { state ->
                                                message = platform.title + " · " + state.detail
                                                cookieInput = ""
                                                cookieTarget = null
                                                reload()
                                            }
                                            .onFailure { err ->
                                                message = platform.title + " · " + MusicAccountRules.errorMessage(err)
                                            }
                                    },
                                ) { Text(MusicAccountText.COOKIE_SUBMIT) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                MusicAccountText.ERROR_UNSUPPORTED + "：扫码 / 短信验证登录方式当前未接入，可使用网页登录或导入 Cookie。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}
