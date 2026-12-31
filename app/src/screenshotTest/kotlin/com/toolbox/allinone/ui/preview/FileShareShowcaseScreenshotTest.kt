package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.filetools.ActiveReceiveProgress
import com.toolbox.allinone.filetools.HistoryFilter
import com.toolbox.allinone.filetools.ShareDeviceRow
import com.toolbox.allinone.filetools.ShareFolderSummaryRow
import com.toolbox.allinone.filetools.ShareHeroCard
import com.toolbox.allinone.filetools.ShareHistoryFilterRow
import com.toolbox.allinone.filetools.ShareHistoryRow
import com.toolbox.allinone.filetools.ShareProtocolStrip
import com.toolbox.allinone.filetools.ShareReceivePanel
import com.toolbox.allinone.filetools.ShareSectionCard
import com.toolbox.allinone.filetools.ShareSelectedFileRow
import com.toolbox.allinone.filetools.ShareTab
import com.toolbox.allinone.filetools.ShareTabSelector
import com.toolbox.allinone.filetools.LanShareService
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

/**
 * v42 文件快传视觉预览：复用真实页面组件与样例状态，
 * 验证发送、接收、历史三个分页的层次、文件类型徽标与「打开/分享/再发送」动作布局。
 */

@Composable
private fun transferTour(content: @Composable () -> Unit) {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { content() }
        }
    }
}

private val sampleHost = LanShareService.HostInfo(
    name = "清风 Pixel 9",
    address = "192.168.1.23",
    port = 39771,
    fingerprint = "7f6a6c3d5f8e9a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123",
    httpPort = 39771,
    tlsPort = 39771,
    tlsCertificateFingerprint = "7f6a6c3d5f8e9a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123",
)

private val samplePeers = listOf(
    LanShareService.Peer(
        name = "书房的平板",
        address = "192.168.1.31",
        port = 39771,
        fingerprint = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef01237f6a6c3d5f8e",
        deviceModel = "Xiaomi Pad 7",
        deviceType = "tablet",
        tlsCertificateFingerprint = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef01237f6a6c3d5f8e",
        qfDeviceId = "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    ),
    LanShareService.Peer(
        name = "清风 Note 14",
        address = "192.168.1.42",
        port = 39771,
        fingerprint = "b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef01237f6a6c3d5f8ea1",
        deviceModel = "Redmi Note 14 Pro",
        deviceType = "mobile",
        tlsCertificateFingerprint = "b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef01237f6a6c3d5f8ea1",
        qfDeviceId = "b2c3d4e5f60718293a4b5c6d7e8f901",
    ),
)

private fun sampleHistory(): List<LanShareService.TransferResult> {
    val now = System.currentTimeMillis()
    return listOf(
        LanShareService.TransferResult(
            name = "年度项目复盘.pdf",
            bytes = 8_642_113,
            success = true,
            message = "已接收并通过 SHA-256 校验",
            traceId = "8f3a2c91d4e5",
            savedUri = "content://media/external/downloads/1001",
            mimeType = "application/pdf",
            direction = LanShareService.DIRECTION_RECEIVED,
            peerName = "书房的平板",
            relativeFolder = "工作资料/2026",
            timestamp = now - 3 * 60_000L,
        ),
        LanShareService.TransferResult(
            name = "IMG_20261219_142011.jpg",
            bytes = 4_512_640,
            success = true,
            message = "发送完成 · 3 个文件全部校验通过",
            traceId = "c91e7b40a2f6",
            sourceUri = "content://media/external/images/media/88",
            mimeType = "image/jpeg",
            direction = LanShareService.DIRECTION_SENT,
            peerName = "清风 Note 14",
            timestamp = now - 38 * 60_000L,
        ),
        LanShareService.TransferResult(
            name = "离线素材包.zip",
            bytes = 128_332_800,
            success = true,
            message = "已接收并通过 SHA-256 校验",
            traceId = "4d2f8e61b7a0",
            savedUri = "content://media/external/downloads/1002",
            mimeType = "application/zip",
            direction = LanShareService.DIRECTION_RECEIVED,
            peerName = "书房的平板",
            relativeFolder = "设计资源",
            timestamp = now - 2 * 60 * 60_000L,
        ),
        LanShareService.TransferResult(
            name = "清风工具箱_v2.6.apk",
            bytes = 48_246_784,
            success = false,
            message = "连接中断：接收端已离开局域网",
            traceId = "e31a6c95f2b8",
            sourceUri = "content://media/external/downloads/88",
            mimeType = "application/vnd.android.package-archive",
            direction = LanShareService.DIRECTION_SENT,
            peerName = "清风 Note 14",
            timestamp = now - 26 * 60 * 60_000L,
        ),
    )
}

@PreviewTest
@Preview(name = "清风快传发送页", widthDp = 390, heightDp = 1465, showBackground = true)
@Composable
fun FileShareSendShowcaseScreenshot() = transferTour {
    ShareHeroCard(
        host = sampleHost,
        status = "直连快传已就绪：TLS 39771 · 分块与 SHA-256 校验已启用",
        discovering = false,
        receivedCount = 3,
        peerCount = 2,
        onCopyAddress = {},
        onDiscover = {},
    )
    ShareProtocolStrip()
    ShareTabSelector(selected = ShareTab.SEND, sendCount = 15, historyCount = 4, receiving = false, onSelect = {})
    ShareSectionCard(
        title = "选择文件",
        subtitle = "15 个文件 · 172.0 MB",
        icon = Icons.Default.UploadFile,
        trailing = { Text("清空", color = MaterialTheme.colorScheme.primary) },
    ) {
        ShareSelectedFileRow(0, "年度项目复盘.pdf", 8_642_113, "application/pdf", onRemove = {})
        ShareSelectedFileRow(1, "IMG_20261219_142011.jpg", 4_512_640, "image/jpeg", onRemove = {})
        ShareSelectedFileRow(2, "展示影片.mp4", 132_582_112, "video/mp4", onRemove = {})
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {}, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                Text("继续添加", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = {}, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                Text("添加文件夹", style = MaterialTheme.typography.labelLarge)
            }
        }
        ShareFolderSummaryRow(count = 12, bytes = 34_603_008, onClear = {})
    }
    ShareSectionCard(
        title = "附近设备",
        subtitle = "已发现 2 台 · 点击设备可多选发送目标",
        icon = Icons.Default.Send,
    ) {
        ShareDeviceRow(peer = samplePeers[0], selected = true, favorite = true, onSelect = {}, onFavorite = {}, onDetail = {})
        ShareDeviceRow(peer = samplePeers[1], selected = false, favorite = false, onSelect = {}, onFavorite = {}, onDetail = {})
    }
    ShareSectionCard(
        title = "开始传输",
        subtitle = "发送到 1 台设备 · 172.0 MB",
        icon = Icons.Default.Send,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("正在发送… 62% · 106.6 MB / 172.0 MB · 12.4 MB/s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        com.toolbox.allinone.ui.theme.QfWavyProgress(
            progress = { com.toolbox.allinone.ui.animation.safeProgress(0.62f) },
            modifier = Modifier.fillMaxWidth().height(16.dp),
        )
        Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text("发送 15 个文件")
        }
    }
}

@PreviewTest
@Preview(name = "清风快传接收页", widthDp = 390, heightDp = 1410, showBackground = true)
@Composable
fun FileShareReceiveShowcaseScreenshot() = transferTour {
    ShareHeroCard(
        host = sampleHost,
        status = "直连快传已就绪：TLS 39771 · 分块与 SHA-256 校验已启用",
        discovering = false,
        receivedCount = 3,
        peerCount = 2,
        onCopyAddress = {},
        onDiscover = {},
    )
    ShareProtocolStrip()
    ShareTabSelector(selected = ShareTab.RECEIVE, sendCount = 0, historyCount = 4, receiving = true, onSelect = {})
    ShareReceivePanel(
        host = sampleHost,
        autoReceive = true,
        onCopy = {},
        onSettings = {},
        receiveProgress = ActiveReceiveProgress(
            name = "设计源文件包.zip",
            writtenBytes = 128_974_848,
            totalBytes = 286_331_392,
            startedAtMs = System.currentTimeMillis() - 9_400L,
        ),
        latestReceived = sampleHistory().first(),
        onOpenReceived = {},
        onShareReceived = {},
        onResendReceived = {},
        onShowHistory = {},
    )
}

@PreviewTest
@Preview(name = "清风快传传输记录", widthDp = 390, heightDp = 1010, showBackground = true)
@Composable
fun FileShareHistoryShowcaseScreenshot() = transferTour {
    ShareTabSelector(selected = ShareTab.HISTORY, sendCount = 0, historyCount = 4, receiving = false, onSelect = {})
    ShareSectionCard(
        title = "传输记录",
        subtitle = "最近 4 条 · 清空记录不会删除已下载文件",
        icon = Icons.Default.UploadFile,
        trailing = { Text("清空", color = MaterialTheme.colorScheme.primary) },
    ) {
        ShareHistoryFilterRow(
            selected = HistoryFilter.ALL,
            counts = mapOf(
                HistoryFilter.ALL to 4,
                HistoryFilter.RECEIVED to 2,
                HistoryFilter.SENT to 2,
                HistoryFilter.FAILED to 1,
            ),
            onSelect = {},
        )
    }
    sampleHistory().forEach { item ->
        ShareHistoryRow(
            item = item,
            onCopyTrace = {},
            onOpen = {},
            onShare = {},
            onResend = {},
        )
    }
}