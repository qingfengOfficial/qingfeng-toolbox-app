package com.toolbox.allinone.filetools

import android.content.Context
import android.security.KeyPairGeneratorSpec
import java.math.BigInteger
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

/**
 * Persistent device identity for LAN TLS discovery and explicit server-certificate pinning.
 *
 * Discovery is intentionally different from file transfer: a discovery TLS socket may inspect a
 * valid self-signed certificate to learn its actual DER fingerprint, but it must never carry file
 * data. Transfer sockets are created only with a fingerprint the user has explicitly confirmed.
 * The server requests a client certificate (mTLS) and accepts only valid self-signed device
 * certificates. File/session authorization remains protected by the user-confirmed receive flow.
 */
class LanShareTlsIdentity(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("qf_lan_tls_trust", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ALIAS = "qingfeng_lanshare_tls_identity_v1"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    }

    data class Identity(val certificate: X509Certificate, val fingerprintSha256: String)

    @Volatile
    private var cachedIdentity: Identity? = null

    fun identity(): Identity {
        cachedIdentity?.let { return it }
        return synchronized(this) {
            cachedIdentity ?: run {
                var keyStore = loadKeyStore()
                if (!keyStore.containsAlias(KEY_ALIAS)) {
                    generateIdentityKey()
                    keyStore = loadKeyStore()
                }
                val cert = keyStore.getCertificate(KEY_ALIAS) as? X509Certificate
                    ?: error("Android Keystore 未返回局域网 TLS 证书")
                Identity(cert, sha256(cert.encoded)).also { cachedIdentity = it }
            }
        }
    }

    /** 【预热】提前在后台线程生成/加载密钥与上下文，避免首次 startHost 期间阻塞调用线程。 */
    fun warmUp() {
        runCatching { identity() }
        runCatching { cachedKeyManagers }
        runCatching { cachedMutualTlsServerContext }
        runCatching { cachedDiscoveryContext }
        Unit
    }

    /** User-confirmed binding: peer device ID -> TLS certificate SHA-256. */
    fun trustPeer(peerDeviceFingerprint: String, certificateFingerprintSha256: String) {
        require(peerDeviceFingerprint.isNotBlank()) { "设备指纹不能为空" }
        val normalized = normalizeFingerprint(certificateFingerprintSha256)
        require(normalized.length == 64) { "证书 SHA-256 指纹格式无效" }
        preferences.edit().putString("peer_${peerDeviceFingerprint.lowercase()}", normalized).apply()
    }

    fun trustedCertificateFingerprint(peerDeviceFingerprint: String): String? =
        preferences.getString("peer_${peerDeviceFingerprint.lowercase()}", null)
            ?.let(::normalizeFingerprint)

    fun isPeerTrusted(peerDeviceFingerprint: String, certificateFingerprintSha256: String): Boolean =
        trustedCertificateFingerprint(peerDeviceFingerprint) == normalizeFingerprint(certificateFingerprintSha256)

    fun revokePeer(peerDeviceFingerprint: String) {
        preferences.edit().remove("peer_${peerDeviceFingerprint.lowercase()}").apply()
    }

    fun trustedPeers(): Map<String, String> = preferences.all.mapNotNull { (key, value) ->
        if (!key.startsWith("peer_") || value !is String) null
        else key.removePrefix("peer_") to normalizeFingerprint(value)
    }.toMap()

    /** Pinned context used for every request that can carry file/session data. */
    fun clientContext(expectedPeerCertificateFingerprint: String): SSLContext {
        val expected = normalizeFingerprint(expectedPeerCertificateFingerprint)
        require(expected.length == 64) { "必须提供有效的证书 SHA-256 指纹" }
        return buildContext(object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = verifyPinned(chain, expected)
            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = verifyPinned(chain, expected)
        })
    }

    /**
     * Discovery-only context. It validates that the remote certificate is currently valid and
     * self-signed, then lets the caller read the actual fingerprint from SSLSession. Never use
     * this context for file uploads, downloads, APKs, text messages or session control.
     */
    fun discoveryClientContext(): SSLContext = cachedDiscoveryContext

    private val cachedSelfSignedTrustManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { selfSignedTrustManager() }

    private val cachedDiscoveryContext: SSLContext by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        buildContext(cachedSelfSignedTrustManager)
    }

    /** Strict mTLS context retained for callers that require only explicitly trusted client pins. */
    fun serverContext(trustedClientCertificateFingerprints: Set<String>): SSLContext {
        val pins = trustedClientCertificateFingerprints.map(::normalizeFingerprint).filter { it.length == 64 }.toSet()
        require(pins.isNotEmpty()) { "尚无已确认的客户端证书，拒绝启动未认证的 TLS 服务" }
        return buildContext(object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = verifyPinned(chain, pins)
            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = verifyPinned(chain, pins)
        })
    }

    /** Self-signed mTLS server used by Cloud LAN directory sharing; client cert is mandatory. */
    fun mutualTlsServerContext(): SSLContext = cachedMutualTlsServerContext

    private val cachedMutualTlsServerContext: SSLContext by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        buildContext(cachedSelfSignedTrustManager)
    }

    fun createPinnedClientSocket(host: String, port: Int, expectedPeerCertificateFingerprint: String): SSLSocket {
        val socket = clientContext(expectedPeerCertificateFingerprint).socketFactory.createSocket(host, port) as SSLSocket
        configureHttp11(socket)
        socket.startHandshake()
        return socket
    }

    /** Wrap an already connected Network-bound socket so TLS uses the selected Android Network. */
    fun createPinnedClientSocket(
        connectedSocket: Socket,
        host: String,
        port: Int,
        expectedPeerCertificateFingerprint: String,
    ): SSLSocket {
        try {
            return (clientContext(expectedPeerCertificateFingerprint).socketFactory
                .createSocket(connectedSocket, host, port, true) as SSLSocket).apply {
                configureHttp11(this)
                startHandshake()
            }
        } catch (error: Throwable) {
            runCatching { connectedSocket.close() }
            throw error
        }
    }

    /** Discovery-only TLS handshake; caller must not reuse it for any payload beyond registration. */
    fun createDiscoveryClientSocket(connectedSocket: Socket, host: String, port: Int): SSLSocket {
        try {
            return (discoveryClientContext().socketFactory.createSocket(connectedSocket, host, port, true) as SSLSocket).apply {
                configureHttp11(this)
                startHandshake()
            }
        } catch (error: Throwable) {
            runCatching { connectedSocket.close() }
            throw error
        }
    }

    fun certificateFingerprint(socket: SSLSocket): String {
        val certificate = socket.session.peerCertificates.firstOrNull() as? X509Certificate
            ?: throw CertificateException("TLS 握手未返回对端 X.509 证书")
        return sha256(certificate.encoded)
    }

    fun createMutualTlsServerSocketForTrustedPeers(port: Int): SSLServerSocket =
        createMutualTlsServerSocket(port, trustedPeers().values.toSet())

    fun createMutualTlsServerSocket(port: Int, trustedClientCertificateFingerprints: Set<String>): SSLServerSocket {
        val socket = serverContext(trustedClientCertificateFingerprints).serverSocketFactory
            .createServerSocket(port) as SSLServerSocket
        socket.needClientAuth = true
        return socket
    }

    fun createSelfSignedMutualTlsServerSocket(port: Int): SSLServerSocket {
        val socket = mutualTlsServerContext().serverSocketFactory.createServerSocket(port) as SSLServerSocket
        configureMutualTlsServerSocket(socket)
        return socket
    }

    /** Create an unbound server socket so a LAN-share host can bind only its selected LAN interface. */
    fun createSelfSignedMutualTlsServerSocketUnbound(): SSLServerSocket {
        val socket = mutualTlsServerContext().serverSocketFactory.createServerSocket() as SSLServerSocket
        configureMutualTlsServerSocket(socket)
        return socket
    }

    /**
     * New direct-transfer listener: self-signed device certificates are accepted, a client
     * certificate is requested but not mandatory, and TLS 1.2/1.3 are the only protocols.
     * No ALPN is negotiated because the direct protocol is not HTTP.
     */
    fun createDirectServerSocketUnbound(): SSLServerSocket {
        val socket = mutualTlsServerContext().serverSocketFactory.createServerSocket() as SSLServerSocket
        val supported = socket.supportedProtocols.toSet()
        socket.enabledProtocols = listOf("TLSv1.3", "TLSv1.2").filter(supported::contains).toTypedArray()
        socket.wantClientAuth = true
        socket.reuseAddress = true
        return socket
    }

    /** Pinned TLS client for the direct protocol. The receiver certificate must match [expected]. */
    fun createDirectClientSocket(host: String, port: Int, expectedPeerCertificateFingerprint: String): SSLSocket {
        val socket = clientContext(expectedPeerCertificateFingerprint).socketFactory
            .createSocket(host, port) as SSLSocket
        val supported = socket.supportedProtocols.toSet()
        socket.enabledProtocols = listOf("TLSv1.3", "TLSv1.2").filter(supported::contains).toTypedArray()
        socket.tcpNoDelay = true
        socket.keepAlive = true
        socket.startHandshake()
        return socket
    }

    private fun configureMutualTlsServerSocket(socket: SSLServerSocket) {
        socket.sslParameters = socket.sslParameters.apply { applicationProtocols = arrayOf("http/1.1") }
        socket.needClientAuth = true
    }

    /** Cloud LAN API uses HTTP/1.1; HTTP/2 flow control can cap large-file throughput. */
    private fun configureHttp11(socket: SSLSocket) {
        socket.sslParameters = socket.sslParameters.apply { applicationProtocols = arrayOf("http/1.1") }
    }

    /** 【性能】KeyManager 只构建一次：AndroidKeyStore 的 load()/KMF.init() 都走 binder。 */
    private val cachedKeyManagers by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        var keyStore = loadKeyStore()
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            generateIdentityKey()
            keyStore = loadKeyStore()
        }
        KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, null)
        }.keyManagers
    }

    private fun buildContext(trustManager: X509TrustManager): SSLContext {
        val keyManagers = cachedKeyManagers
        return SSLContext.getInstance("TLS").apply {
            init(keyManagers, arrayOf(trustManager), SecureRandom())
        }
    }

    private fun selfSignedTrustManager(): X509TrustManager = object : X509TrustManager {
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = verifySelfSigned(chain)
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = verifySelfSigned(chain)
    }

    private fun verifyPinned(chain: Array<out X509Certificate>, expected: String) = verifyPinned(chain, setOf(expected))

    private fun verifyPinned(chain: Array<out X509Certificate>, pins: Set<String>) {
        require(chain.isNotEmpty()) { "TLS 对端未提供证书" }
        val certificate = chain.first()
        certificate.checkValidity(Date())
        val actual = sha256(certificate.encoded)
        if (actual !in pins) throw CertificateException("TLS 证书指纹不匹配；连接已拒绝")
    }

    /** Verify a self-signed X.509 device certificate without trusting an arbitrary CA chain. */
    private fun verifySelfSigned(chain: Array<out X509Certificate>) {
        if (chain.isEmpty()) throw CertificateException("TLS 对端未提供客户端证书")
        val certificate = chain.first()
        certificate.checkValidity(Date())
        if (certificate.subjectX500Principal != certificate.issuerX500Principal) {
            throw CertificateException("仅接受快传协议风格的自签名设备证书")
        }
        try {
            certificate.verify(certificate.publicKey)
        } catch (error: Exception) {
            throw CertificateException("设备证书自签名校验失败", error)
        }
    }

    @Synchronized
    private fun generateIdentityKey() {
        val start = Date(System.currentTimeMillis() - 86_400_000L)
        val end = Date(System.currentTimeMillis() + 20L * 365 * 86_400_000L)
        val spec = KeyPairGeneratorSpec.Builder(app)
            .setAlias(KEY_ALIAS)
            .setSubject(X500Principal("CN=Qingfeng LAN Share"))
            .setSerialNumber(BigInteger.valueOf(System.currentTimeMillis().coerceAtLeast(1L)))
            .setStartDate(start)
            .setEndDate(end)
            .setKeySize(2048)
            .build()
        KeyPairGenerator.getInstance("RSA", KEYSTORE_PROVIDER).apply { initialize(spec) }.generateKeyPair()
    }

    private fun loadKeyStore(): KeyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }

    private fun normalizeFingerprint(value: String): String = value
        .replace(":", "")
        .replace(" ", "")
        .uppercase()

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02X".format(it) }
}
