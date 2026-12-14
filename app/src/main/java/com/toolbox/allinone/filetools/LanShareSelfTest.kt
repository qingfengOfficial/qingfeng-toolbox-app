package com.toolbox.allinone.filetools

import android.content.Context
import com.toolbox.allinone.filetools.direct.DirectProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 本机底层自检：检查 TLS 设备身份、局域网地址和直连协议端口是否就绪。
 *
 * 不做本机回环传输，避免接收端占用 39771 端口影响正在运行的接收服务；真正的字节
 * 校验由每台设备之间的 SHA-256 完成帧负责。
 */
object LanShareSelfTest {
    data class Outcome(val success: Boolean, val detail: String)

    suspend fun run(context: Context): Outcome = withContext(Dispatchers.IO) {
        runCatching {
            val identity = LanShareTlsIdentity(context)
            identity.identity()
            val address = LanShareService(context).localIpv4()
            val detail = buildString {
                append("直连快传底层就绪")
                append("\nTLS 设备身份：").append(identity.identity().fingerprintSha256.take(16)).append("…")
                append("\n局域网地址：").append(address.ifBlank { "未检测到（请确认已连接 Wi-Fi）" })
                append("\n传输端口：").append(DirectProtocol.TCP_PORT).append(" · 发现端口：").append(DirectProtocol.DISCOVERY_PORT)
                append("\n协议版本：v").append(DirectProtocol.VERSION).append(" · 分块上限：")
                    .append(DirectProtocol.MAX_CHUNK_BYTES / 1024).append(" KB")
            }
            val success = address.isNotBlank()
            Outcome(success, if (success) detail else detail + "\n未连接到局域网，接收端无法被附近设备发现。")
        }.getOrElse { error ->
            Outcome(false, "底层自检异常：${error.message ?: error.javaClass.simpleName}")
        }
    }
}
