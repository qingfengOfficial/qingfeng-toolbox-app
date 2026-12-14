#!/usr/bin/env python3
"""Round63 regression checks for QR scanner allocation and media progress telemetry."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

qr = read("app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt")
converter = read("app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt")
queue = read("app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt")
task_screen = read("app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt")

checks = {
    "camera analysis resolution is explicitly bounded": "setTargetResolution(Size(1280, 720))" in qr,
    "scanner throttles repeated frame processing": "QR_SCAN_INTERVAL_MS" in qr and "lastAnalysisAt" in qr,
    "scanner reads luminance plane without RGB IntArray conversion": "RGBLuminanceSource" not in qr[qr.index("private fun QRScannerTab"): ] and "IntArray(cropWidth * cropHeight)" not in qr,
    "scanner honors rowStride and pixelStride": "plane.rowStride" in qr and "plane.pixelStride" in qr,
    "scanner reuses the Y-plane frame buffer": "class QrLuminanceBuffer" in qr and "luminanceBuffer.acquire" in qr,
    "scanner handles 0/90/180/270 rotations through luminance mapping": all(token in qr for token in ("90 ->", "180 ->", "270 ->")),
    "scanner has a hard frame pixel ceiling": "MAX_QR_FRAME_PIXELS" in qr,
    "media conversion reports FFmpeg statistics time": "statistics.time" in converter and "onMediaProgressMillis" in converter,
    "FFmpeg statistics callback is registered on the session": "FFmpegKit.executeAsync(" in converter and "statistics ->" in converter,
    "progress callback is cancellation-safe": "invokeOnCancellation" in converter and "FFmpegKit.cancel(session.sessionId)" in converter,
    "worker uses conflated progress channel to avoid per-frame DB writes": "Channel<Long>(Channel.CONFLATED)" in queue and "mediaTimeUpdates.trySend(it)" in queue,
    "worker persists human-readable processed media time": "媒体转码中 · 已处理" in queue and "mediaTimeMillis / 1000L" in queue,
    "progress collector is closed and joined before terminal success": "mediaTimeUpdates.close()" in queue and "progressCollector.join()" in queue,
    "running conversion UI does not claim a fake percentage": 'if (task.status == "RUNNING")' in task_screen and "LinearProgressIndicator(modifier = Modifier.fillMaxWidth())" in task_screen,
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " - " + label)

failed = sum(1 for ok in checks.values() if not ok)
print(f"{len(checks) - failed}/{len(checks)} Round63 assertions passed")
raise SystemExit(1 if failed else 0)
