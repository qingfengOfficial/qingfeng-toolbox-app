/*
 * 上次启动闪退报告弹窗（R124）。
 *
 * 崩溃发生时不可能弹窗（进程正在死），所以流程是：
 *   LogGuard 崩溃兜底 → CrashReportStore 落盘 → 下次进入应用时由本弹窗展示。
 * 用户可以「复制」到剪贴板、「保存」到 下载/清风工具箱/log/、「删除」不再提示。
 *
 * 局限：ContentProvider 阶段（WorkManager/Room 初始化）的崩溃早于 Application.onCreate，
 * Java 兜底装不上，这类崩溃本弹窗拿不到，需要系统崩溃弹窗/导出 logcat。
 */
package com.toolbox.allinone.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.core.log.CrashReportStore
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfPopupDefaults

private const val PREVIEW_CHARS = 20_000

@Composable
fun CrashReportDialog() {
    val context = LocalContext.current
    // 只在进入界面时读一次；读完就置空，本次运行不再重复打扰。
    var report by remember { mutableStateOf(runCatching { CrashReportStore.latest(context) }.getOrNull()) }
    val current = report ?: return

    fun closeAndAcknowledge() {
        CrashReportStore.acknowledgeAll(context)
        report = null
    }

    Dialog(
        onDismissRequest = { closeAndAcknowledge() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = QfPopupDefaults.dialogShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "上次启动时出现了闪退",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${current.title} · ${current.timeLabel}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                text = current.text.take(PREVIEW_CHARS) +
                                    if (current.text.length > PREVIEW_CHARS) "\n…（已截断，点「保存」拿完整报告）" else "",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = {
                        val ok = CrashReportStore.copyToClipboard(context, current)
                        toast(context, if (ok) "报告已复制到剪贴板" else "复制失败")
                    }) { Text("复制") }
                    TextButton(onClick = {
                        val ok = CrashReportStore.saveToDownloads(context, current)
                        toast(
                            context,
                            if (ok) "已保存到 下载/清风工具箱/log/" else "保存失败",
                        )
                    }) { Text("保存") }
                    TextButton(onClick = {
                        CrashReportStore.delete(context, current)
                        report = runCatching { CrashReportStore.latest(context) }.getOrNull()
                        toast(context, "已删除这条报告")
                    }) { Text("删除") }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { closeAndAcknowledge() }) { Text("知道了") }
                }
            }
        }
    }
}

private fun toast(context: android.content.Context, text: String) {
    runCatching { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
}
