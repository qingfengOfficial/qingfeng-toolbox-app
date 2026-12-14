from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt").read_text()
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareScreen.kt").read_text()
manifest = ROOT / "app/src/main/AndroidManifest.xml"
routes = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt").read_text()
main = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text()
file_tools = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileToolsScreen.kt").read_text()
local = ROOT / "integrations/localsend"

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

ET.parse(manifest)
manifest_text = manifest.read_text()
check("manifest XML parses", True)
check("Cloud LAN service declared non-exported", 'android:name=".filetools.cloudlan.CloudLanShareService"' in manifest_text and 'android:exported="false"' in manifest_text)
check("dataSync FGS permission declared", 'android.permission.FOREGROUND_SERVICE_DATA_SYNC' in manifest_text)
check("wake lock permission declared", 'android.permission.WAKE_LOCK' in manifest_text)
check("SAF tree picker used", "OpenDocumentTree()" in screen and "takePersistableUriPermission" in screen)
check("service binds TLS socket to selected private LAN address", "findWifiLanAddress()" in service and "isSiteLocalAddress" in service and "socket.bind(InetSocketAddress(bindAddress, 0), 32)" in service and "SSLServerSocket" in service)
check("service does not bind wildcard socket", "socket.bind(InetSocketAddress(bindAddress, 0), 32)" in service and "socket.bind(InetSocketAddress(0)" not in service)
check("temporary high-entropy token generated", "UUID.randomUUID()" in service and "randomToken()" in service)
check("token checked before routes", "constantTimeEquals(token" in service and service.index("constantTimeEquals(token") < service.index('when (path)'))
check("remote API is GET/HEAD only", 'method != "GET" && method != "HEAD"' in service and 'Read-only server' in service)
check("no upload or delete route", '"/upload"' not in service and '"/delete"' not in service and '"/api/write"' not in service)
check("document URIs originate from selected tree", "buildChildDocumentsUriUsingTree(treeUri!!, docId)" in service and "registry[key] = child" in service)
check("download requires registry key", "id?.let { registry[it] }" in service)
check("Range support", 'headers["range"]' in service and 'Content-Range' in service and 'Accept-Ranges' in service)
check("large unknown-length files stream chunked", "Transfer-Encoding: chunked" in service and "source.read(buffer)" in service)
check("bounded client worker pool", "Executors.newFixedThreadPool(5)" in service)
check("stop revokes token and closes socket", "activeSockets.toList().forEach" in service and "generation.incrementAndGet()" in service and "server?.close()" in service and '.remove("token")' in service and 'putBoolean("running", false)' in service)
check("notification has stop action", '"停止共享"' in service and "ACTION_STOP" in service)
check("QR contains native pairing JSON rather than a web URL", "BarcodeFormat.QR_CODE" in screen and "CloudLanPairing(hostAddress, port, token, fingerprint).toJson()" in screen and "?token=$token" not in screen)
check("service exposes native JSON APIs and no HTML browser page", all(x in service for x in ["/api/info", "/api/list", "/download"]) and "browserPage()" not in service and "text/html" not in service)
check("host stop preserves SAF tree URI but revokes session credentials", '.remove("token")' in service and '.remove("host_address")' in service and '.remove("port")' in service and '.putString("tree_uri", uri.toString())' in service and 'releasePersistableUriPermission' not in service)
check("fast-transfer route opens the unified LocalSend transfer center", 'composable(QfRoutes.FILE_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }' in main)
check("legacy E32 login screen is no longer active route", "CloudDriveScreen(navController)" not in main and "CLOUD_DRIVE = CLOUD_LAN_SHARE" in routes)
check("legacy cloud route points to the same transfer center", 'const val CLOUD_LAN_SHARE = "cloud_lan_share"' in routes and 'composable(QfRoutes.CLOUD_LAN_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }' in main)
check("file tools show one unified LAN transfer action", 'FileToolAction("局域网传输中心"' in file_tools and "云枢局域网共享" not in file_tools)
check("LocalSend native core screen wired", "FileShareScreen(" in (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LocalSendHostEntryScreen.kt").read_text())
check("LocalSend Apache protocol reference retained", (local / "upstream/LICENSE").exists() and (local / "upstream/packages/core/Cargo.toml").exists())
check("Flutter AAR bridge and build scripts removed", not (local / "android-host-bridge-template").exists() and not (local / "prepare_flutter_module.sh").exists() and not (local / "finalize_host_integration.sh").exists())

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
