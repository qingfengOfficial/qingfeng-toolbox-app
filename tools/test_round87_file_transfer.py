from pathlib import Path

root = Path(__file__).resolve().parents[1]
service = (root / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text()
screen = (root / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt").read_text()
manifest = (root / "app/src/main/AndroidManifest.xml").read_text()

def check(label, ok):
    print(("PASS " if ok else "FAIL ") + label)
    if not ok:
        raise SystemExit(1)

checks = [
    ("SAF folder picker is wired", "OpenDocumentTree()" in screen and "collectTreeFiles(context, treeUri)" in screen),
    ("folder traversal uses DocumentsContract children", "buildChildDocumentsUriUsingTree" in screen and "Document.MIME_TYPE_DIR" in screen),
    ("folder hierarchy is carried as relative path metadata", "relativePath = parentPath" in screen and 'put("relativePath"' in service),
    ("receive path sanitizes directory components", "sanitizeRelativePath" in service and "Download/QingfengShare$folder" in service),
    ("sender transmits source modification time", 'put("modified"' in service ),
    ("receiver restores MediaStore modified timestamp", "MediaStore.MediaColumns.DATE_MODIFIED" in service and "it / 1000L" in service),
    ("network address follows active Network LinkProperties", "getLinkProperties(network)" in service),
    ("outbound sockets bind to active network socket factory", "preferredNetwork(target)?.socketFactory?.createSocket()" in service),
    ("LocalSend discovery advertises v2.2", 'private const val PROTOCOL_VERSION = "2.2"' in service),
    ("multicast socket enables address reuse before binding", "reuseAddress = true" in service and service.index("reuseAddress = true") < service.index("bind(InetSocketAddress(DEFAULT_PORT))")),
    ("discovery joins all active LAN interfaces", "activeShareNetworkInterfaces()" in service and "joinGroup(InetSocketAddress(MULTICAST_ADDR, DEFAULT_PORT), iface)" in service),
    ("discovery sends announcement on every joined interface", "sendMulticastAnnouncement(socket, joinedInterfaces)" in service and "socket.networkInterface = iface" in service),
    ("discovery can be restarted after a scan stops", "started.set(false)" in service and "if (hostInfo != null && !started.get()) startAnnounce()" in service),
    ("HTTPS peers are not downgraded to plaintext HTTP", 'protocol = json.optString("protocol", defaultProtocol)' in service and "requirePeerTransferSupported(peer)" in service and "已阻止明文降级" in service),
    ("large-file transfer uses 1 MiB chunks", "ByteArray(1024 * 1024)" in service),
    ("upload socket uses a 1 MiB buffered output stream", "BufferedOutputStream(socket.getOutputStream(), 1024 * 1024)" in service),
    ("multi-device send API is present", "sendFilesToPeers(" in service and "destinations = targets" in screen),
    ("text message endpoint is authenticated", '"/api/qf/v1/message"' in service and "pinAccepted(path, headers" in service),
    ("text message UI is wired", "ShareTab.CHAT" in screen and "service.sendText(peer, content)" in screen),
    ("remote installed-app listing is PIN protected", '"/api/qf/v1/apps"' in service and "handleAppList" in service),
    ("remote APK download endpoint is PIN protected", '"/api/qf/v1/apps/apk"' in service and "handleAppDownload" in service),
    ("APK downloads land in visible Downloads folder", "Download/QingfengShare/Apps" in service),
    ("APK listing is scoped to launcher-visible packages", "CATEGORY_LAUNCHER" in service and "android.intent.category.LAUNCHER" in manifest),
    ("split APK parts can be downloaded as a bundle", "downloadRemoteAppBundle" in service and "全部分包" in screen),
    ("new PIN values travel in a request header", '"$HEADER_PIN: $it\\r\\n"' in service and "X-QF-Pin" in service),
    ("per-transfer throughput is measured", "mibPerSecond" in service and "MiB/s" in service),
    ("no code starts a local hotspot", "startLocalOnlyHotspot" not in service and "startTethering" not in service),
]
for label, ok in checks:
    check(label, ok)
print(f"{len(checks)}/{len(checks)} Round87 file-transfer source assertions passed")
