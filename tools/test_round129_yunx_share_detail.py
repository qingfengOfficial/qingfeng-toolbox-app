#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
resolve = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/ResolveScreen.kt").read_text(encoding="utf-8")
detail = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/resolve/ShareDetailScreen.kt").read_text(encoding="utf-8")
dialog = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/resolve/DownloadLinkDialog.kt").read_text(encoding="utf-8")
model = (root / "feature-yunx/src/main/kotlin/com/yunx/app/data/network/model/ShareModels.kt").read_text(encoding="utf-8")
app_version = (root / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
checks = {
    "ResolveScreen propagates embedded mode to share detail": "embeddedInToolbox = embeddedInToolbox" in resolve and "ShareDetailScreen(" in resolve,
    "ResolveScreen passes platform identity to download dialog": "platformLabel = viewModel.sharePlatform.displayName" in resolve,
    "share detail defaults to standalone-compatible mode": "embeddedInToolbox: Boolean = false" in detail,
    "embedded result summary displays actual SharePlatform": "viewModel.sharePlatform.displayName" in detail and "当前目录" in detail,
    "file type label distinguishes image/video/audio/text": all(x in detail for x in ['PreviewKind.IMAGE -> "图片"', 'PreviewKind.VIDEO -> "视频"', 'PreviewKind.AUDIO -> "音频"', 'PreviewKind.TEXT -> "文本"']),
    "file type label covers documents archives and installers": all(x in detail for x in ['"pdf"', '"zip"', '"apk"']),
    "embedded file rows add only visual border": "border = if (embeddedInToolbox)" in detail,
    "embedded file row type badge remains optional": "if (embeddedInToolbox)" in detail and "ShareFileKindBadge(file)" in detail,
    "download dialog supports embedded-only platform header": "embeddedInToolbox: Boolean = false" in dialog and "platformLabel?.takeIf" in dialog,
    "download dialog labels HLS separately from direct links": 'if (link.isHls) "HLS" else "直链"' in dialog,
    "download size is display-only": "formatSize(link.size)" in dialog,
    "original direct URL remains displayed and copied verbatim": all(x in dialog for x in ["text = link.downloadUrl", "copyToClipboard(context, link.downloadUrl)"]),
    "download action still calls the existing ViewModel flow": "onDownload = { viewModel.startDownload(link) }" in resolve,
    "download link model remains unchanged": all(x in model for x in ["val downloadUrl: String", "val size: Long", "val isHls: Boolean = false"]),
    "Round129 announcement and release notice updated": "v2_3_round129_yunx_share_detail_2026_12_02" in app_version and "YunX 解析结果与取链界面清风化" in app_version,
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " " + name)
assert all(checks.values()), "Round129 YunX share detail contract failed"
print(f"Round129 contract: {sum(checks.values())}/{len(checks)}")
