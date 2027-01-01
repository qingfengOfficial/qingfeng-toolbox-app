from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone/update"

probe = (SRC / "GithubAccelProbe.kt").read_text(encoding="utf-8")
auto = (SRC / "AutoUpdateDialog.kt").read_text(encoding="utf-8")
software = (SRC / "SoftwareUpdateDialog.kt").read_text(encoding="utf-8")

probe_host = probe[probe.index("fun GithubAccelProbeHost()"):]
update_dialog = auto[auto.index("fun UpdateAvailableDialog("):auto.index("@Composable\nprivate fun UpdateDownloadPanel")]

checks = {
    "探活弹窗禁止点外部、返回键和系统栏穿透": all(x in probe_host for x in [
        "onDismissRequest = {}",
        "dismissOnBackPress = false",
        "dismissOnClickOutside = false",
        "usePlatformDefaultWidth = false",
        "decorFitsSystemWindows = false",
    ]),
    "探活弹窗遮罩铺满整屏并预留系统栏安全区": (
        "Modifier\n                .fillMaxSize()\n                .clickable(" in probe_host
        and "onClick = {}" in probe_host
        and ".systemBarsPadding()" in probe_host
    ),
    "探活弹窗只有明确的取消按钮能调用取消": (
        probe.count("GithubAccelProbeHub.cancel()") == 1
        and "onClick = { GithubAccelProbeHub.cancel() }" in probe_host
        and "onDismissRequest = {}" in probe_host
    ),
    "更新下载弹窗外部点击和返回键不再关闭/暂停": all(x in update_dialog for x in [
        "DialogProperties(",
        "dismissOnClickOutside = false",
        "dismissOnBackPress = false",
    ]) and "DialogProperties(usePlatformDefaultWidth = false)" not in update_dialog,
    "软件更新面板外部点击不再关闭": (
        "dismissOnClickOutside = false" in software
        and "DialogProperties(usePlatformDefaultWidth = false)" not in software
    ),
    "探活弹窗取消后仍清理状态与活动信号": (
        "activeCancel?.complete(Unit)" in probe
        and "_state.value = null" in probe
        and "if (activeCancel === cancelSignal) activeCancel = null" in probe
    ),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
passed = sum(checks.values())
print(f"{passed}/{len(checks)} Round v52 probe/update dialog touch guard assertions passed.")
raise SystemExit(0 if passed == len(checks) else 1)
