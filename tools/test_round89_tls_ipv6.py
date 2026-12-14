#!/usr/bin/env python3
"""Round89 TLS pinning foundation and IPv6 discovery static regression checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text(encoding="utf-8")
tls = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareTlsIdentity.kt").read_text(encoding="utf-8")

def check(label: str, passed: bool) -> None:
    print(("PASS " if passed else "FAIL ") + label)
    if not passed:
        raise SystemExit(1)

checks = [
    ("IPv6 multicast group matches LocalSend v2.2 ff12::fd3a:e420", "0xff.toByte(), 0x12" in service and "0xfd.toByte(), 0x3a" in service and "0xe4.toByte(), 0x20" in service),
    ("IPv6 discovery uses an INET6 datagram channel", "DatagramChannel.open(StandardProtocolFamily.INET6)" in service),
    ("IPv6 sockets join the multicast group on each interface", "channel.join(group, iface)" in service),
    ("IPv6 multicast interface, TTL and loop are configured", "StandardSocketOptions.IP_MULTICAST_IF" in service and "StandardSocketOptions.IP_MULTICAST_TTL" in service and "StandardSocketOptions.IP_MULTICAST_LOOP" in service),
    ("IPv6 and IPv4 LAN addresses are eligible for interface discovery", "isLinkLocalAddress || address.isSiteLocalAddress" in service and "isinstance" not in service),
    ("IPv6 announcements are sent and received", "sendIpv6Announcements()" in service and "receiveIpv6Announcements()" in service),
    ("IPv6 channels are closed on discovery stop", "closeIpv6DiscoveryChannels()" in service),
    ("IPv6 Host header uses bracketed literal and escaped zone ID", 'address.replace("%", "%25")' in service and 'if (address.contains(":")) "[${address.replace("%", "%25")}]"' in service),
    ("TLS identity is backed by Android Keystore", 'KeyStore.getInstance(KEYSTORE_PROVIDER)' in tls and '"AndroidKeyStore"' in tls),
    ("TLS identity certificate fingerprint uses SHA-256 DER bytes", 'sha256(cert.encoded)' in tls and 'MessageDigest.getInstance("SHA-256")' in tls),
    ("Peer trust requires explicit certificate fingerprint binding", "fun trustPeer(" in tls and "require(normalized.length == 64)" in tls),
    ("TLS trust manager rejects unpinned certificates", "if (actual !in pins) throw" in tls),
    ("mTLS server requires client authentication", "socket.needClientAuth = true" in tls),
    ("optional strict TLS server factory refuses startup without pretrusted client certificates", "尚无已确认的客户端证书" in tls),
    ("discovery device ID and TLS certificate fingerprint remain distinct", "distinct from the UDP discovery device ID" in service),
    ("HTTPS peers require an explicit pin and reject plaintext downgrade", "requirePeerTransferSupported(peer)" in service and "已阻止明文降级" in service),
]
for label, ok in checks:
    check(label, ok)
print(f"{len(checks)}/{len(checks)} Round89 TLS/IPv6 assertions passed")
