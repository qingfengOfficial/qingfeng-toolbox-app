#!/usr/bin/env python3
"""Round91 LAN transfer lifecycle and UI regression checks."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
SERVICE = (ROOT / 'app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt').read_text(encoding='utf-8')
SCREEN = (ROOT / 'app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt').read_text(encoding='utf-8')

def check(label, ok):
    print(('PASS ' if ok else 'FAIL ') + label)
    if not ok:
        raise SystemExit(1)

checks = [
    ('duplicate pending approval from the same peer is rejected instead of overwriting its request', 'pendingIncomingPeerKeys.putIfAbsent(peerKey, requestId)' in SERVICE and 'Another approval request from this device is pending' in SERVICE),
    ('multi-device progress denominator accounts for every destination', 'perDestinationBytes * destinationMultiplier' in SCREEN),
    ('pending approval requests are indexed by source IP and mTLS certificate', 'pendingIncomingPeerKeys' in SERVICE and 'pendingPeerKey(incoming, senderTlsFingerprint)' in SERVICE),
    ('LocalSend cancel without sessionId can cancel a pending approval', 'pendingIncomingPeerKeys.remove(pendingKey)' in SERVICE and 'pendingIncoming.remove(pendingRequestId)?.complete(false)' in SERVICE),
    ('pending peer index is removed after user decision', 'pendingIncomingPeerKeys.remove(peerKey, requestId)' in SERVICE),
    ('pending peer index is cleared when service stops', 'pendingIncomingPeerKeys.clear()' in SERVICE),
    ('discovery callback merges against the latest state holder', 'val currentPeers = peersState.value' in SCREEN and 'peersState.value = if (identity != null)' in SCREEN),
    ('browser share link uses HTTP browser-compatible listener', 'host?.let { "http://${it.address}:${it.httpPort}" }' in SCREEN),
    ('device-to-device TLS port remains independent', 'peer.port' in SCREEN and 'peer.protocol.equals("https"' in SCREEN),
    ('transfer panel shows live throughput', 'speedBytesPerSecond' in SCREEN and 'formatShareBytes(speedBytesPerSecond)' in SCREEN),
    ('transfer panel exposes per-file progress', 'progressMap.entries.sortedBy' in SCREEN and 'progressValue.first / 100f' in SCREEN),
    ('duplicate cancel action removed', SCREEN.count('Text("取消传输")') == 0),
]
for label, ok in checks:
    check(label, ok)
print(f'{len(checks)}/{len(checks)} Round91 assertions passed')
