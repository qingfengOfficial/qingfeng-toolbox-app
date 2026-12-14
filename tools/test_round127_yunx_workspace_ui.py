#!/usr/bin/env python3
from pathlib import Path
root = Path(__file__).resolve().parents[1]
main = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/MainScreen.kt").read_text()
resolve = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/ResolveScreen.kt").read_text()
drive = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/DriveScreen.kt").read_text()
download = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/DownloadScreen.kt").read_text()
checks = {
    "embedded flag passed to resolve": "embeddedInToolbox = embeddedInToolbox" in main and "onIncomingLinkConsumed = onIncomingLinkConsumed" in main,
    "embedded flag passed to account center": "onSubPageChange = { driveSubPageOpen = it }" in main and "embeddedInToolbox = embeddedInToolbox" in main,
    "embedded flag passed to downloads": "onIncomingAddUrlConsumed = onIncomingAddUrlConsumed" in main and "embeddedInToolbox = embeddedInToolbox" in main,
    "resolve page has Qingfeng branded intro": "分享链接解析" in resolve and "embeddedInToolbox" in resolve,
    "resolve retains original parser action": "viewModel.startVideoResolve(link, pwd)" in resolve,
    "account center has branded intro": "网盘账号中心" in drive and "embeddedInToolbox" in drive,
    "account login callbacks retained": "onAddAccount" in drive and "onQuarkLogin" in drive,
    "download page has branded intro": "下载任务" in download and "embeddedInToolbox" in download,
    "download controls retained": "viewModel.pauseAll()" in download and "viewModel.resumeAll()" in download,
    "download queue retained": "viewModel.tasks.collectAsState()" in download,
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " " + name)
assert all(checks.values()), "Round127 YunX workspace contract failed"
print(f"Round127 contract: {sum(checks.values())}/{len(checks)}")
