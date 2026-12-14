#!/usr/bin/env python3
"""Round96 superseded readiness contract: native Kotlin core, no Flutter embedding."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
entry = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LocalSendHostEntryScreen.kt").read_text()
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt").read_text()
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text()
checks = {
    "native Compose screen is wired into unified hub": "FileShareScreen(" in entry and "embedded = true" in entry,
    "Cloud LAN remains a separate hub mode": "CloudLanShareScreen(" in entry,
    "native LocalSend v2.2 protocol version": 'PROTOCOL_VERSION = "2.2"' in service,
    "multicast discovery and registration exist": "sendMulticastAnnouncement" in service and "handleAnnouncement" in service and "handleRegister" in service,
    "core upload/download/cancel endpoints exist": all(x in service for x in ("prepare-upload", "prepare-download", "handleUpload", "handleDownload", "handleCancel")),
    "native UI can be embedded": "embedded: Boolean = false" in screen,
    "no Flutter Activity bridge": "LocalSendFlutterActivity" not in entry and not (ROOT / "integrations/localsend/android-host-bridge-template").exists(),
    "no AAR build scripts": not (ROOT / "integrations/localsend/prepare_flutter_module.sh").exists() and not (ROOT / "integrations/localsend/finalize_host_integration.sh").exists(),
}
for name, ok in checks.items(): print(f"{'PASS' if ok else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round96 native readiness assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
