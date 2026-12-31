package com.toolbox.allinone.filetools

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.toolbox.allinone.filetools.direct.DirectClient
import com.toolbox.allinone.filetools.direct.DirectDiscovery
import com.toolbox.allinone.filetools.direct.DirectFileSpec
import com.toolbox.allinone.filetools.direct.DirectOffer
import com.toolbox.allinone.filetools.direct.DirectPeer
import com.toolbox.allinone.filetools.direct.DirectProtocol
import com.toolbox.allinone.filetools.direct.DirectServer
import com.toolbox.allinone.filetools.direct.DirectSession
import com.toolbox.allinone.filetools.direct.DirectSendResult
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 清风直连快传：TLS 1.2/1.3 + 一对 TCP 连接 + 分块流式发送 + SHA-256 校验。
 *
 * 发现、握手、清单、接收审批、文件块与完成帧遵循 FastShare v1 局域网协议；不再包含
 * 旧版 HTTP 兼容服务、PIN 或严格兼容模式。界面层只依赖下面这些数据类和回调。
 */
class LanShareService(private val context: Context) {
    data class Peer(
        val name: String,
        val address: String,
        val port: Int,
        val fingerprint: String = "",
        val deviceModel: String = "",
        val deviceType: String = "mobile",
        val download: Boolean = true,
        val token: String = "",
        val protocol: String = "direct",
        val tlsCertificateFingerprint: String = "",
        val qfDeviceId: String = "",
        val sessionId: String = "",
    )

    data class HostInfo(
        val name: String,
        val address: String,
        val port: Int,
        val fingerprint: String,
        val download: Boolean = true,
        val httpPort: Int = port,
        val tlsPort: Int = 0,
        val tlsCertificateFingerprint: String = "",
    )

    data class TransferResult(
        val name: String,
        val bytes: Long,
        val success: Boolean,
        val message: String,
        val traceId: String = "",
        /** 接收文件落盘后的 MediaStore URI；仅接收成功项可能非空。 */
        val savedUri: String = "",
        /** 发送源文件的 URI；用于历史记录再次发送，仅发送项可能非空。 */
        val sourceUri: String = "",
        val mimeType: String = "",
        /** received / sent */
        val direction: String = DIRECTION_RECEIVED,
        val peerName: String = "",
        val relativeFolder: String = "",
        val timestamp: Long = 0L,
    )

    companion object {
        const val DIRECTION_RECEIVED = "received"
        const val DIRECTION_SENT = "sent"
    }

    data class IncomingFile(
        val id: String,
        val name: String,
        val size: Long,
        val mimeType: String,
    )

    data class IncomingRequest(
        val requestId: String,
        val address: String,
        val files: List<IncomingFile>,
        val respond: (Boolean) -> Unit,
        val tlsCertificateFingerprint: String? = null,
    )

    data class SendFileSpec(
        val id: String = UUID.randomUUID().toString().replace("-", "").lowercase(),
        val name: String,
        val size: Long,
        val mimeType: String,
        val open: () -> InputStream,
        val uri: Uri? = null,
        val modified: Long? = null,
        val relativePath: String = "",
    )

    private val app = context.applicationContext
    private val identity = LanShareTlsIdentity(app)
    private val prefs = app.getSharedPreferences("qf_file_share", Context.MODE_PRIVATE)
    private val pendingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    @Volatile private var hostInfo: HostInfo? = null
    @Volatile private var server: DirectServer? = null
    @Volatile private var discovery: DirectDiscovery? = null
    @Volatile private var directClient: DirectClient? = null
    @Volatile private var onReceivedCallback: ((TransferResult) -> Unit)? = null
    @Volatile private var onIncomingRequest: ((IncomingRequest) -> Unit)? = null
    @Volatile private var onReceiveProgress: ((String, String, Long, Long) -> Unit)? = null
    @Volatile private var onPeerCallback: ((Peer) -> Unit)? = null

    fun localIpv4(): String {
        runCatching {
            val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val link = manager.getLinkProperties(manager.activeNetwork) ?: return@runCatching ""
            link.linkAddresses
                .map { it.address }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
                ?: ""
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        var result = ""
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList().forEach { network ->
                if (!network.isUp || network.isLoopback) return@forEach
                network.inetAddresses.toList().forEach { address ->
                    if (result.isBlank() && address is Inet4Address && !address.isLoopbackAddress && address.isSiteLocalAddress) {
                        result = address.hostAddress.orEmpty()
                    }
                }
            }
        }
        return result
    }

    private fun deviceName(): String {
        val system = runCatching {
            Settings.Global.getString(app.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull().orEmpty().trim()
        if (system.isNotBlank()) return system.take(80)
        return "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "清风设备" }.take(80)
    }

    fun startHost(onReceived: (TransferResult) -> Unit): HostInfo {
        stop()
        identity.warmUp()
        val address = localIpv4().ifBlank { throw IllegalStateException("未连接到局域网，无法启动接收服务") }
        val certificate = identity.identity().fingerprintSha256.lowercase()
        val deviceId = certificate.take(32)
        // Each Receive start gets a fresh 128-bit session, so an old sender cannot reuse a stale session.
        val sessionId = UUID.randomUUID().toString().replace("-", "").lowercase()
        val name = deviceName()
        val session = DirectSession(
            address = address,
            port = DirectProtocol.TCP_PORT,
            sessionId = sessionId,
            certificateFingerprint = certificate,
            deviceId = deviceId,
            displayName = name,
        )
        onReceivedCallback = onReceived
        val receiveServer = DirectServer(app, identity, object : DirectServer.Callbacks {
            override fun onOffer(offer: DirectOffer, respond: (Boolean) -> Unit) {
                val auto = autoReceiveEnabled()
                if (auto) {
                    respond(true)
                    return
                }
                val handler = onIncomingRequest
                if (handler == null) {
                    respond(false)
                    return
                }
                val requestId = UUID.randomUUID().toString()
                val deferred = CompletableDeferred<Boolean>()
                pendingApprovals[requestId] = deferred
                val request = IncomingRequest(
                    requestId = requestId,
                    address = offer.senderName,
                    files = offer.files.map { IncomingFile(it.id, it.name, it.size, it.mimeType) },
                    respond = { accepted ->
                        pendingApprovals.remove(requestId)?.complete(accepted)
                        respond(accepted)
                    },
                    tlsCertificateFingerprint = offer.senderFingerprint,
                )
                runCatching { handler(request) }.onFailure {
                    pendingApprovals.remove(requestId)
                    deferred.complete(false)
                    respond(false)
                }
            }

            override fun onProgress(fileName: String, written: Long, total: Long) {
                onReceiveProgress?.invoke("", fileName, written, total)
            }

            override fun onFileReceived(
                fileName: String,
                bytes: Long,
                savedUri: String,
                mimeType: String,
                senderName: String,
                relativeFolder: String,
            ) {
                onReceivedCallback?.invoke(
                    TransferResult(
                        name = fileName,
                        bytes = bytes,
                        success = true,
                        message = "已接收并通过 SHA-256 校验",
                        traceId = UUID.randomUUID().toString().take(12),
                        savedUri = savedUri,
                        mimeType = mimeType,
                        direction = DIRECTION_RECEIVED,
                        peerName = senderName,
                        relativeFolder = relativeFolder,
                        timestamp = System.currentTimeMillis(),
                    ),
                )
            }

            override fun onStatus(message: String) = Unit
        })
        if (!receiveServer.start(session)) {
            throw IllegalStateException("接收端口 ${DirectProtocol.TCP_PORT} 无法绑定，请检查是否被占用")
        }
        server = receiveServer
        val info = HostInfo(
            name = name,
            address = address,
            port = DirectProtocol.TCP_PORT,
            fingerprint = certificate,
            download = true,
            httpPort = DirectProtocol.TCP_PORT,
            tlsPort = DirectProtocol.TCP_PORT,
            tlsCertificateFingerprint = certificate,
        )
        hostInfo = info
        val broadcast = DirectDiscovery(app)
        broadcast.start(session)
        broadcast.setPeerCallback { peer ->
            onPeerCallback?.invoke(peer.toUiPeer())
        }
        discovery = broadcast
        return info
    }

    fun discover(onPeerCb: (Peer) -> Unit) {
        onPeerCallback = onPeerCb
        discovery?.let {
            it.setPeerCallback { peer -> onPeerCallback?.invoke(peer.toUiPeer()) }
            it.query()
        }
    }

    fun stopDiscovery() {
        onPeerCallback = null
        discovery?.setPeerCallback(null)
    }

    fun stop() {
        onPeerCallback = null
        runCatching { directClient?.cancel() }
        directClient = null
        pendingApprovals.values.forEach { it.complete(false) }
        pendingApprovals.clear()
        runCatching { discovery?.stop() }
        discovery = null
        runCatching { server?.stop() }
        server = null
        hostInfo = null
    }

    fun host(): HostInfo? = hostInfo

    fun localTlsCertificateFingerprint(): String = identity.identity().fingerprintSha256.lowercase()

    suspend fun warmUpTls() = withContext(Dispatchers.IO) { identity.warmUp() }

    fun trustPeerTlsCertificate(peer: Peer, certificateFingerprintSha256: String) {
        val device = peer.qfDeviceId.ifBlank { peer.fingerprint }.ifBlank { peer.address }
        identity.trustPeer(device, certificateFingerprintSha256)
    }

    fun isPeerTlsCertificateTrusted(peer: Peer, certificateFingerprintSha256: String): Boolean {
        val device = peer.qfDeviceId.ifBlank { peer.fingerprint }.ifBlank { peer.address }
        return identity.isPeerTrusted(device, certificateFingerprintSha256)
    }

    fun revokePeerTlsTrust(peer: Peer) {
        val device = peer.qfDeviceId.ifBlank { peer.fingerprint }.ifBlank { peer.address }
        identity.revokePeer(device)
    }

    fun trustedTlsPeers(): Map<String, String> = identity.trustedPeers()

    fun isPeerTlsCertificateTrusted(peer: Peer): Boolean =
        peer.tlsCertificateFingerprint.takeIf { it.isNotBlank() }?.let {
            isPeerTlsCertificateTrusted(peer, it)
        } ?: false

    fun autoReceiveEnabled(): Boolean = prefs.getBoolean("auto_receive", false)
    fun setAutoReceive(enabled: Boolean) {
        prefs.edit().putBoolean("auto_receive", enabled).apply()
    }

    fun isFavorite(peer: Peer): Boolean = prefs.getStringSet("favorites", emptySet())
        .orEmpty()
        .contains(favoriteKey(peer))

    fun setFavorite(peer: Peer, favorite: Boolean) {
        val values = prefs.getStringSet("favorites", emptySet()).orEmpty().toMutableSet()
        if (favorite) values += favoriteKey(peer) else values -= favoriteKey(peer)
        prefs.edit().putStringSet("favorites", values).apply()
    }

    private fun favoriteKey(peer: Peer): String =
        peer.qfDeviceId.ifBlank { peer.fingerprint }.ifBlank { "${peer.address}:${peer.port}" }

    fun setIncomingRequestHandler(handler: ((IncomingRequest) -> Unit)?) {
        onIncomingRequest = handler
    }

    fun setReceiveProgressHandler(handler: ((String, String, Long, Long) -> Unit)?) {
        onReceiveProgress = handler
    }

    fun decideIncoming(requestId: String, accepted: Boolean) {
        pendingApprovals.remove(requestId)?.complete(accepted)
    }

    suspend fun sendFilesToPeers(
        peers: List<Peer>,
        files: List<SendFileSpec>,
        onProgress: (Peer, Int, Int) -> Unit,
    ): Map<Peer, List<TransferResult>> {
        val results = LinkedHashMap<Peer, List<TransferResult>>()
        for (peer in peers) {
            results[peer] = sendFiles(peer, files) { index, percent ->
                onProgress(peer, index, percent)
            }
        }
        return results
    }

    suspend fun sendFiles(
        peer: Peer,
        files: List<SendFileSpec>,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): List<TransferResult> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext emptyList()
        val client = DirectClient(app, identity).also { directClient = it }
        val specs = files.mapIndexed { index, file ->
            DirectFileSpec(
                id = directFileId(peer, file, index),
                name = DirectProtocol.safeFileName(file.name),
                size = file.size.coerceAtLeast(0),
                mimeType = file.mimeType.ifBlank { "application/octet-stream" },
                folder = DirectProtocol.safeFolder(file.relativePath.takeIf { it.isNotBlank() }),
                open = file.open,
            )
        }
        val outcome = client.send(
            peer = DirectPeer(
                deviceId = peer.qfDeviceId.ifBlank { peer.fingerprint },
                name = peer.name,
                address = peer.address,
                port = peer.port,
                sessionId = peer.sessionId.ifBlank { peer.qfDeviceId }.ifBlank { peer.fingerprint.take(32) },
                certificateFingerprint = peer.tlsCertificateFingerprint.ifBlank { peer.fingerprint },
                platform = peer.deviceType,
            ),
            files = specs,
            senderName = deviceName(),
            onProgress = { index, percent, _ -> onProgress(index, percent) },
        )
        if (directClient === client) directClient = null
        val now = System.currentTimeMillis()
        if (outcome.success) {
            files.map { file ->
                TransferResult(
                    name = file.name,
                    bytes = file.size.coerceAtLeast(0),
                    success = true,
                    message = outcome.message,
                    traceId = UUID.randomUUID().toString().take(12),
                    sourceUri = file.uri?.toString().orEmpty(),
                    mimeType = file.mimeType,
                    direction = DIRECTION_SENT,
                    peerName = peer.name,
                    relativeFolder = file.relativePath,
                    timestamp = now,
                )
            }
        } else if (files.isEmpty()) {
            listOf(
                TransferResult(
                    name = "发送任务",
                    bytes = 0L,
                    success = false,
                    message = outcome.message,
                    traceId = UUID.randomUUID().toString().take(12),
                    direction = DIRECTION_SENT,
                    peerName = peer.name,
                    timestamp = now,
                ),
            )
        } else {
            files.map { file ->
                TransferResult(
                    name = file.name,
                    bytes = file.size.coerceAtLeast(0),
                    success = false,
                    message = outcome.message,
                    traceId = UUID.randomUUID().toString().take(12),
                    sourceUri = file.uri?.toString().orEmpty(),
                    mimeType = file.mimeType,
                    direction = DIRECTION_SENT,
                    peerName = peer.name,
                    relativeFolder = file.relativePath,
                    timestamp = now,
                )
            }
        }
    }

    fun cancelSession(peer: Peer, sessionId: String) {
        runCatching { directClient?.cancel() }
        runCatching { server?.cancelActive() }
    }

    private fun directFileId(peer: Peer, file: SendFileSpec, index: Int): String {
        val seed = "${peer.qfDeviceId}:${file.uri}:${file.name}:$index:${System.nanoTime()}"
        return DirectProtocol.sha256Hex(seed).take(32)
    }

    private fun DirectPeer.toUiPeer() = Peer(
        name = name,
        address = address,
        port = port,
        fingerprint = certificateFingerprint,
        deviceModel = platform.orEmpty(),
        deviceType = platform ?: "mobile",
        download = true,
        token = "",
        protocol = "direct",
        tlsCertificateFingerprint = certificateFingerprint,
        qfDeviceId = deviceId,
        sessionId = sessionId,
    )
}
