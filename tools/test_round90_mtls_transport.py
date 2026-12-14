#!/usr/bin/env python3
"""Round90 LocalSend-aligned mTLS transport and session-identity static checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
service_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt"
tls_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareTlsIdentity.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt"
service = service_path.read_text(encoding="utf-8")
tls = tls_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")


def check(label: str, passed: bool) -> None:
    print(("PASS " if passed else "FAIL ") + label)
    if not passed:
        raise SystemExit(1)


def function_body(source: str, signature: str) -> str:
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 0
    in_string = False
    escaped = False
    for i in range(brace, len(source)):
        ch = source[i]
        if in_string:
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_string = False
            continue
        if ch == '"':
            in_string = True
        elif ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                return source[brace:i + 1]
    raise AssertionError(f"unclosed body: {signature}")


checks = [
    ("LocalSend v2 fingerprint field is the TLS certificate SHA-256", 'put("fingerprint", localProtocolFingerprint())' in service and 'put("qfDeviceId", fingerprint)' in service),
    ("TLS listener is advertised only with a valid 64-hex certificate fingerprint", 'identityFingerprint.matches(Regex("[0-9A-Fa-f]{64}"))' in service and 'tlsPort = secureServer?.localPort ?: 0' in service),
    ("HTTP browser endpoint and mTLS transfer endpoint use separate ports", 'httpPort = httpServer.localPort' in service and 'tlsPort = secureServer?.localPort ?: 0' in service),
    ("mTLS TLS server requires client certificate authentication", 'createLocalSendCompatibleMutualTlsServerSocket(port)' in service and 'socket.needClientAuth = true' in tls),
    ("inbound LocalSend-compatible mTLS accepts valid self-signed client certs", 'localSendCompatibleServerContext(): SSLContext = cachedLocalSendServerContext' in tls and 'private val cachedLocalSendServerContext' in tls and 'private fun selfSignedTrustManager()' in tls and 'certificate.verify(certificate.publicKey)' in tls),
    ("discovery-only TLS socket is separate from certificate-pinned transfer socket", 'createDiscoveryClientSocket(raw' in service and 'createPinnedClientSocket(raw' in service),
    ("TLS discovery verifies announced fingerprint against actual certificate", 'announcedFingerprint != actualFingerprint' in service and 'responseFingerprint != actualFingerprint' in service),
    ("outgoing device registration claims our actual certificate fingerprint", 'put("fingerprint", localProtocolFingerprint())' in service and 'writeAscii(out, "POST /api/localsend/v2/register HTTP/1.1' in service),
    ("server rejects TLS registration when claimed fingerprint differs from client cert", 'claimedFingerprint != presentedCertificate' in service and 'TLS certificate fingerprint mismatch' in service),
    ("prepare-upload binds claimed sender identity to mTLS client certificate", 'normalizeCertificateFingerprint(senderFingerprint) != senderTlsFingerprint' in service),
    ("incoming upload session stores authenticated certificate fingerprint", 'val remoteCertificateFingerprint: String?' in service and 'remoteCertificateFingerprint = senderTlsFingerprint' in service),
    ("each upload chunk request must match session IP and certificate identity", 'val presentedCertificate = peerTlsFingerprint(socket)' in function_body(service, 'private suspend fun handleUpload(') and 'session.remoteCertificateFingerprint != presentedCertificate' in function_body(service, 'private suspend fun handleUpload(')),
    ("reverse download session is bound to the same TLS certificate", 'remoteCertificateFingerprint = presentedCertificate' in function_body(service, 'private fun handlePrepareDownload(') and 'session.remoteCertificateFingerprint != presentedCertificate' in function_body(service, 'private fun handleDownload(')),
    ("all outbound file bytes use the pinned connection connector", 'connectPeerSocket(peer, 8_000)' in function_body(service, 'private suspend fun uploadOne(') and 'activeSocket.use' in function_body(service, 'private suspend fun uploadOne(')),
    ("session and control JSON use pinned connector", 'connectPeerSocket(peer, 8_000).use { socket ->' in function_body(service, 'private fun httpJsonPost(')),
    ("APK listing and download use pinned connector", service.count('connectPeerSocket(peer, 8_000).use { socket ->') >= 3 and 'activeSocket.use' in function_body(service, 'private suspend fun uploadOne(')),
    ("HTTPS transfer is blocked until user-confirmed pin matches handshake fingerprint", 'trustedCertificateFingerprint(peer.fingerprint)' in service and 'discoveredPin != expectedPin' in service),
    ("UI offers explicit trust and revoke actions", '我已核对指纹，信任设备' in screen and '撤销信任' in screen),
    ("UI shows local certificate fingerprint for out-of-band comparison", '本机 TLS 证书 SHA-256' in screen and '复制本机 TLS 指纹' in screen),
    ("UI shows authenticated sender certificate fingerprint on incoming prompt", 'request.tlsCertificateFingerprint' in screen),
    ("browser URL uses HTTP compatibility port, not secure transfer port", "host?.let { \"http://${it.address}:${it.httpPort}\" }" in screen),
    ("no HTTPS peer path silently retries plaintext HTTP", 'requirePeerTransferSupported(peer)' in service and '已阻止明文降级和错误设备连接' in service),
    ("LocalSend PIN is sent in the standard query parameter", '"$path${separator}pin=${URLEncoder.encode(normalizedPin, "UTF-8")}"' in service),
    ("app listing and APK extension normalize PIN locally", service.count('val normalizedPin = pin?.filter(Char::isDigit)?.take(8).orEmpty()') >= 2),
    ("fallback discovery no longer references a response object before creation", 'val announced = normalizeCertificateFingerprint(json.optString("fingerprint"))' not in service),
    ("mTLS certificate authorizes LocalSend download GET without repeating PIN", 'presentedCertificate == null && !pinAccepted(path, headers' in function_body(service, 'private fun handleDownload(')),
    ("mTLS certificate authorizes LocalSend cancel without repeating PIN", 'presentedCertificate == null && !pinAccepted(path, headers' in function_body(service, 'private fun handleCancel(')),
    ("plain-HTTP favorites cannot auto-accept a spoofable sender fingerprint", 'senderTlsFingerprint != null &&' in function_body(service, 'private suspend fun handlePrepareUpload(')),
    ("reverse-download sessions cannot be rebound to another certificate on the same IP", 'session.remoteCertificateFingerprint != presentedCertificate' in function_body(service, 'private fun handlePrepareDownload(')),
    ("service documentation accurately describes dual HTTP and mTLS listeners", '本机同时提供 HTTP 兼容入口与独立 mTLS 设备传输入口' in service),
    ("client sockets explicitly negotiate HTTP/1.1 with ALPN", 'applicationProtocols = arrayOf("http/1.1")' in tls),
    ("mTLS server explicitly negotiates HTTP/1.1 with ALPN", 'socket.sslParameters = socket.sslParameters.apply { applicationProtocols = arrayOf("http/1.1") }' in tls),
]

for label, ok in checks:
    check(label, ok)
print(f"{len(checks)}/{len(checks)} Round90 mTLS transport assertions passed")
