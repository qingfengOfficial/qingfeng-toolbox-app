#!/usr/bin/env python3
"""Round88 LAN discovery / protocol-safety static regression checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt").read_text(encoding="utf-8")
notice = (ROOT / "third_party/LocalSend-reference/README.md").read_text(encoding="utf-8")
license_text = (ROOT / "third_party/LocalSend-reference/LICENSE").read_text(encoding="utf-8")

def check(label: str, passed: bool) -> None:
    print(("PASS " if passed else "FAIL ") + label)
    if not passed:
        raise SystemExit(1)

checks = [
    ("LocalSend protocol version matches upstream 2.2", 'private const val PROTOCOL_VERSION = "2.2"' in service),
    ("Wi-Fi and Ethernet are both eligible LAN transports", "TRANSPORT_WIFI" in service and "TRANSPORT_ETHERNET" in service),
    ("all current LAN interfaces are enumerated", "private fun activeShareNetworkInterfaces(): List<NetworkInterface>" in service and "manager.allNetworks" in service),
    ("UDP socket enables address reuse before bind", service.index("reuseAddress = true") < service.index("bind(InetSocketAddress(DEFAULT_PORT))")),
    ("multicast group membership is per interface", "joinGroup(InetSocketAddress(MULTICAST_ADDR, DEFAULT_PORT), iface)" in service and "leaveGroup(InetSocketAddress(MULTICAST_ADDR, DEFAULT_PORT), iface)" in service),
    ("membership refreshes after network changes", "refreshMulticastMembership(socket, joinedInterfaces, activeShareNetworkInterfaces())" in service),
    ("announcement is sent on each interface", "socket.networkInterface = iface" in service and "sendMulticastAnnouncement(socket, joinedInterfaces)" in service),
    ("discovery stop invalidates previous job generation", "announceGeneration.incrementAndGet()" in service and "announceGeneration.get() == generation" in service),
    ("discovery can restart after explicit stop", "if (hostInfo != null && !started.get()) startAnnounce()" in service),
    ("peer protocol is parsed and surfaced", 'protocol = json.optString("protocol", defaultProtocol)' in service and 'peer.protocol.uppercase(Locale.ROOT)' in screen),
    ("HTTPS peer is gated by explicit certificate pin before API calls", "requirePeerTransferSupported(peer)" in service and "尚未信任此设备" in service),
    ("same fingerprint peer endpoints are merged in UI", "currentPeers.filterNot { it.fingerprint == identity } + peer" in screen),
    ("LocalSend license is accurately recorded as Apache 2.0", "Apache License 2.0" in notice and "Apache License" in license_text and "Version 2.0" in license_text),
    ("no LocalSend application source is claimed as copied", "No LocalSend Dart, Rust, or Android application source files were copied" in notice),
]
for label, ok in checks:
    check(label, ok)
print(f"{len(checks)}/{len(checks)} Round88 LAN discovery assertions passed")
