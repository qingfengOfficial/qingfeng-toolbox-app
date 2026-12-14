from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]

def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")

hub = read("app/src/main/java/com/toolbox/allinone/filetools/LocalSendHostEntryScreen.kt")
service = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt")
client = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareClient.kt")
screen = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareScreen.kt")
tls = read("app/src/main/java/com/toolbox/allinone/filetools/LanShareTlsIdentity.kt")
qr = read("app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt")
routes = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
manifest = read("app/src/main/AndroidManifest.xml")

ET.fromstring(manifest)
checks = {
    "same transfer center presents LocalSend and Cloud LAN modes": all(x in hub for x in ('Text("设备互传")', 'Text("云枢目录共享")', 'FileShareScreen(', 'CloudLanShareScreen(')),
    "legacy file-share route enters unified center": 'composable(QfRoutes.FILE_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }' in routes,
    "legacy cloud route enters unified center": 'composable(QfRoutes.CLOUD_LAN_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }' in routes,
    "hub entry does not stop or clear cloud share": all(x not in hub for x in ('stopService(Intent(context, CloudLanShareService::class.java))', 'releasePersistableUriPermission', 'legacyPrefs.edit().clear()')),
    "SAF tree permission is persisted": "takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)" in screen,
    "stop revokes session data but does not remove selected tree URI": all(x in service for x in ('.remove("token")', '.remove("host_address")', '.remove("port")', '.putBoolean("running", false)')) and '.remove("tree_uri")' not in service,
    "server uses TLS SSLServerSocket": "SSLServerSocket" in service and "createLocalSendCompatibleMutualTlsServerSocketUnbound" in tls,
    "server requires client certificate": "socket.needClientAuth = true" in tls,
    "server binds only selected private IPv4 interface": "socket.bind(InetSocketAddress(bindAddress, 0), 32)" in service and "isSiteLocalAddress" in service,
    "temporary token is sent only in authorization header": 'headers["authorization"]' in service and 'setRequestProperty("Authorization", "Bearer ${pairing.token}")' in client and "?token=" not in service,
    "server enforces read-only methods": 'method != "GET" && method != "HEAD"' in service,
    "server does not expose HTML web UI": "browserPage()" not in service and "text/html" not in service and '"/api/list"' in service,
    "native API includes metadata directory and download": all(x in service for x in ('"/api/info"', '"/api/list"', '"/download"')),
    "directory item IDs resolve through SAF URI registry": "registry[key] = child" in service and "id?.let { registry[it] }" in service,
    "client pins server SHA-256 certificate": "clientContext(pairing.fingerprint)" in client and "verifyPinned" in tls,
    "pairing parser rejects non-private arbitrary hosts": "isSiteLocalAddress" in client and "isLinkLocalAddress" in client,
    "remote downloads use Android Save As and pass resume metadata": "ActivityResultContracts.CreateDocument" in screen and "client.download(" in screen and "expectedBytes = node.size" in screen and "expectedModified = node.modified" in screen,
    "remote filename is sanitized before Save As": "safeCloudDownloadName(node.name)" in screen and "character.code < 0x20" in screen,
    "QR contains native pairing JSON": "CloudLanPairing(hostAddress, port, token, fingerprint).toJson()" in screen and "?token=" not in screen,
    "app includes reusable in-app QR scanner": "fun QrScannerContent(onResult: (String) -> Unit)" in qr and "QrScannerContent" in screen,
    "starting state prevents duplicate start taps": 'putBoolean("starting", true)' in service and 'Text("正在启动云枢服务，请稍候…"' in screen,
    "keystore warm-up runs on service worker": "workers.execute { startSharingOnWorker(uri, runGeneration) }" in service and "tlsIdentity.warmUp()" in service,
    "service exposes stop action in notification": '"停止共享"' in service and "ACTION_STOP" in service,
    "no upload write or delete endpoint": all(x not in service for x in ('"/upload"', '"/delete"', '"/api/write"')),
    "LocalSend path uses native Kotlin protocol screen": "FileShareScreen(" in hub and "embedded = true" in hub,
    "LocalSend is no longer blocked on Flutter AAR": "不使用 Flutter" in read("integrations/localsend/README.md") and "Flutter AAR" not in hub,
}

for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + name)
failed = [name for name, passed in checks.items() if not passed]
print(f"RESULT: {len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
